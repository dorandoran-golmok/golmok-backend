package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.golmok.adapter.in.scheduler.NoiseCollectScheduler;
import com.golmok.adapter.out.metrics.MicrometerNoiseCollectionMetrics;
import com.golmok.application.port.in.CollectNoiseUseCase;
import com.golmok.application.port.in.CollectNoiseUseCase.CollectionResult;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.application.port.out.SdotClientException;
import com.golmok.application.port.out.SdotClientPort;
import com.golmok.application.port.out.SdotSensorQueryPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.NoiseTestData;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class NoiseCollectorServiceTest extends IntegrationTestSupport {

  private static final String A = "COLLECTA0001";
  private static final String B = "COLLECTB0001";
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-07T14:25:00Z"), ZoneOffset.UTC);

  @Autowired SdotSensorQueryPort sdotSensorQueryPort;
  @Autowired NoiseReadingRepositoryPort noiseReadingRepositoryPort;

  private final JdbcTemplate ownerJdbc = ownerJdbc();
  private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
  private final List<LocalDateTime> requestedHours = new ArrayList<>();

  @BeforeEach
  void setUp() {
    NoiseTestData.reset(ownerJdbc);
    NoiseTestData.useOnlySensors(ownerJdbc, 1L, A, B);
    ownerJdbc.update(
        "INSERT INTO sdot_sensor (serial, location_name) VALUES ('UNLINKED0001', '미연결') ON CONFLICT DO NOTHING");
  }

  private CollectNoiseUseCase service(SdotClientPort client) {
    return new NoiseCollectorService(
        client,
        sdotSensorQueryPort,
        noiseReadingRepositoryPort,
        new MicrometerNoiseCollectionMetrics(meterRegistry),
        CLOCK,
        3,
        3);
  }

  private static NoiseReading reading(String serial, LocalDateTime hour, String avg) {
    return new NoiseReading(
        serial,
        NoiseCalendar.hourOf(hour),
        null,
        new BigDecimal(avg),
        new BigDecimal(avg),
        1,
        NoiseSource.API,
        null);
  }

  private long rows() {
    return ownerJdbc.queryForObject("SELECT count(*) FROM noise_reading", Long.class);
  }

  @Test
  @DisplayName("현재 시각(KST) 기준 직전 3시간을 조회하고 등록된 센서만 저장한다")
  void collectsRecentHoursForRegisteredSensors() {
    SdotClientPort client =
        (hour, serials) -> {
          requestedHours.add(hour);
          assertThat(serials).containsExactlyInAnyOrder(A, B);
          return List.of(
              reading(A, hour, "50"), reading(B, hour, "55"), reading("UNLINKED0001", hour, "90"));
        };

    CollectionResult result = service(client).collectRecent();

    assertThat(requestedHours)
        .containsExactly(
            LocalDateTime.parse("2026-12-07T23:00"),
            LocalDateTime.parse("2026-12-07T22:00"),
            LocalDateTime.parse("2026-12-07T21:00"));
    assertThat(result).isEqualTo(new CollectionResult(3, 0, 6, 6));
    assertThat(rows()).isEqualTo(6L);
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT count(*) FROM noise_reading WHERE sensor_serial = 'UNLINKED0001'", Long.class))
        .isZero();
    assertThat(meterRegistry.get("golmok.sdot.fetch").tag("result", "success").counter().count())
        .isEqualTo(3.0);
    assertThat(meterRegistry.get("golmok.sdot.readings.saved").counter().count()).isEqualTo(6.0);
    assertThat(
            meterRegistry.get("golmok.sdot.sensor.last.measured").tag("serial", A).gauge().value())
        .isEqualTo(NoiseCalendar.hourOf(LocalDateTime.parse("2026-12-07T23:00")).getEpochSecond());
  }

  @Test
  @DisplayName("한 번에 모든 센서가 오지 않으면 그 시간을 다시 조회한다")
  void repeatsUntilAllSensorsCovered() {
    LocalDateTime hour = LocalDateTime.parse("2026-12-07T22:00");
    SdotClientPort client =
        (h, serials) -> {
          requestedHours.add(h);
          return requestedHours.size() == 1 ? List.of(reading(A, h, "50")) : List.of(reading(B, h, "55"));
        };

    CollectionResult result = service(client).collectHours(List.of(hour));

    assertThat(requestedHours).hasSize(2);
    assertThat(result.savedRows()).isEqualTo(2);
  }

  @Test
  @DisplayName("한 시간이 실패해도 나머지 시간은 저장하고 예외가 밖으로 나가지 않는다")
  void failuresAreContained() {
    SdotClientPort client =
        (hour, serials) -> {
          if (hour.getHour() == 23) {
            throw new SdotClientException("http_500", "S-DoT HTTP 오류 500");
          }
          if (hour.getHour() == 22) {
            throw new IllegalStateException("boom");
          }
          return List.of(reading(A, hour, "50"), reading(B, hour, "51"));
        };

    CollectionResult result = service(client).collectRecent();

    assertThat(result.failedHours()).isEqualTo(2);
    assertThat(rows()).isEqualTo(2L);
    assertThat(
            meterRegistry
                .get("golmok.sdot.fetch")
                .tags("result", "failure", "reason", "http_500")
                .counter()
                .count())
        .isEqualTo(1.0);

    CollectNoiseUseCase exploding =
        new CollectNoiseUseCase() {
          @Override
          public CollectionResult collectRecent() {
            throw new IllegalStateException("boom");
          }

          @Override
          public CollectionResult collectHours(List<LocalDateTime> sensingHours) {
            throw new IllegalStateException("boom");
          }
        };
    assertThatCode(() -> new NoiseCollectScheduler(exploding).collect()).doesNotThrowAnyException();
  }

  @Test
  @DisplayName("같은 시간을 다시 수집해도 행 수는 같다")
  void recollectIsIdempotent() {
    SdotClientPort client =
        (hour, serials) -> List.of(reading(A, hour, "50"), reading(B, hour, "51"));

    service(client).collectRecent();
    service(client).collectRecent();

    assertThat(rows()).isEqualTo(6L);
  }

  @Test
  @DisplayName("등록된 센서가 없으면 호출하지 않는다")
  void noSensorsNoCalls() {
    ownerJdbc.update("DELETE FROM alley_sensor");
    SdotClientPort client =
        (hour, serials) -> {
          requestedHours.add(hour);
          return List.of();
        };

    assertThat(service(client).collectRecent().hours()).isZero();
    assertThat(requestedHours).isEmpty();
  }
}
