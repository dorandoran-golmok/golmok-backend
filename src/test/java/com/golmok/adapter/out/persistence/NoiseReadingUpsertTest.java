package com.golmok.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.NoiseTestData;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class NoiseReadingUpsertTest extends IntegrationTestSupport {

  private static final String SERIAL = "TESTSENSOR01";
  private static final Instant HOUR = NoiseCalendar.hourOf(LocalDateTime.parse("2026-11-23T21:00"));

  @Autowired NoiseReadingRepositoryPort noiseReadingRepositoryPort;

  private final JdbcTemplate ownerJdbc = ownerJdbc();

  @BeforeEach
  void setUp() {
    NoiseTestData.reset(ownerJdbc);
    NoiseTestData.registerSensor(ownerJdbc, 1L, SERIAL);
  }

  private NoiseReading reading(String avg, int dataNo, NoiseSource source, String providerAt) {
    return new NoiseReading(
        SERIAL,
        HOUR,
        new BigDecimal(avg).subtract(BigDecimal.ONE),
        new BigDecimal(avg).add(BigDecimal.ONE),
        new BigDecimal(avg),
        dataNo,
        source,
        providerAt == null ? null : Instant.parse(providerAt));
  }

  private NoiseReading stored() {
    List<NoiseReading> rows =
        noiseReadingRepositoryPort.findBySensors(List.of(SERIAL), HOUR, HOUR.plusSeconds(3600));
    assertThat(rows).hasSize(1);
    return rows.get(0);
  }

  @Test
  @DisplayName("DATA_NO 2는 1을 덮어쓴다")
  void correctedOverwritesRealtime() {
    noiseReadingRepositoryPort.upsertAll(List.of(reading("50", 1, NoiseSource.API, "2026-11-23T12:07:21Z")));
    noiseReadingRepositoryPort.upsertAll(List.of(reading("55.5", 2, NoiseSource.CSV, "2026-11-23T12:30:00Z")));

    NoiseReading stored = stored();
    assertThat(stored.dataNo()).isEqualTo(2);
    assertThat(stored.noiseAvg()).isEqualByComparingTo("55.5");
    assertThat(stored.source()).isEqualTo(NoiseSource.CSV);
  }

  @Test
  @DisplayName("DATA_NO 1은 저장된 2를 덮지 못한다")
  void realtimeDoesNotOverwriteCorrected() {
    noiseReadingRepositoryPort.upsertAll(List.of(reading("55", 2, NoiseSource.API, "2026-11-23T12:30:00Z")));
    int changed =
        noiseReadingRepositoryPort.upsertAll(List.of(reading("50", 1, NoiseSource.API, "2026-11-23T13:00:00Z")));

    assertThat(changed).isZero();
    assertThat(stored().noiseAvg()).isEqualByComparingTo("55");
    assertThat(stored().dataNo()).isEqualTo(2);
  }

  @Test
  @DisplayName("같은 값을 다시 수집해도 행은 하나이고 값이 같다")
  void sameDataNoIsIdempotent() {
    NoiseReading reading = reading("50", 1, NoiseSource.API, "2026-11-23T12:07:21Z");
    noiseReadingRepositoryPort.upsertAll(List.of(reading));
    noiseReadingRepositoryPort.upsertAll(List.of(reading));

    assertThat(ownerJdbc.queryForObject("SELECT count(*) FROM noise_reading", Long.class)).isEqualTo(1L);
    assertThat(stored())
        .usingRecursiveComparison()
        .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
        .isEqualTo(reading);
  }

  @Test
  @DisplayName("DATA_NO가 같으면 제공처 수집 시각이 늦은 값만 덮어쓴다")
  void sameDataNoKeepsLaterProviderTime() {
    noiseReadingRepositoryPort.upsertAll(List.of(reading("51", 1, NoiseSource.API, "2026-11-23T13:19:43Z")));
    noiseReadingRepositoryPort.upsertAll(List.of(reading("50", 1, NoiseSource.API, "2026-11-23T12:07:21Z")));

    assertThat(stored().noiseAvg()).isEqualByComparingTo("51");
  }

  @Test
  @DisplayName("값이 비어 있는 시간도 저장되고 앱 계정으로 갱신할 수 있다")
  void missingValuesAreStored() {
    NoiseReading empty = new NoiseReading(SERIAL, HOUR, null, null, null, 1, NoiseSource.API, null);
    noiseReadingRepositoryPort.upsertAll(List.of(empty));
    noiseReadingRepositoryPort.upsertAll(List.of(reading("50", 1, NoiseSource.API, "2026-11-23T12:07:21Z")));

    assertThat(stored().noiseAvg()).isEqualByComparingTo("50");
  }
}
