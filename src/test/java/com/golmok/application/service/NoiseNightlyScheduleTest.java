package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.adapter.in.scheduler.NoiseCollectScheduler;
import com.golmok.adapter.in.scheduler.NoiseGradeScheduler;
import com.golmok.adapter.out.metrics.MicrometerNoiseCollectionMetrics;
import com.golmok.application.port.in.GradeNoiseUseCase;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.application.port.out.SdotClientException;
import com.golmok.application.port.out.SdotClientPort;
import com.golmok.application.port.out.SdotSensorQueryPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseReadingSelection;
import com.golmok.domain.model.noise.NoiseSource;
import com.golmok.domain.model.noise.SensingFormat;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.NoiseTestData;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

class NoiseNightlyScheduleTest extends IntegrationTestSupport {

  private static final String COLON_SENSOR = "NIGHTCOLON01";
  private static final String DASH_SENSOR = "NIGHTDASH001";
  private static final LocalDate DAY = LocalDate.of(2026, 12, 9);
  private static final LocalDateTime DASH_UPLOAD = DAY.plusDays(1).atTime(0, 20);

  @Autowired SdotSensorQueryPort sdotSensorQueryPort;
  @Autowired NoiseReadingRepositoryPort noiseReadingRepositoryPort;
  @Autowired GradeNoiseUseCase gradeNoiseUseCase;

  private final JdbcTemplate ownerJdbc = ownerJdbc();
  private final MutableClock clock = new MutableClock();
  private boolean failRefetch;

  @BeforeEach
  void setUp() {
    NoiseTestData.reset(ownerJdbc);
    NoiseTestData.useOnlySensors(ownerJdbc, 1L, COLON_SENSOR, DASH_SENSOR);
    failRefetch = false;
  }

  private LocalDateTime now() {
    return LocalDateTime.ofInstant(clock.instant(), NoiseCalendar.ZONE);
  }

  private static Instant kst(LocalDateTime time) {
    return time.atZone(NoiseCalendar.ZONE).toInstant();
  }

  private List<NoiseReading> provider(LocalDateTime hour) {
    LocalDateTime now = now();
    if (failRefetch && now.isAfter(DASH_UPLOAD) && hour.toLocalDate().equals(DAY)) {
      throw new SdotClientException("http_503", "S-DoT HTTP 오류 503");
    }
    List<NoiseReading> rows = new ArrayList<>();
    LocalDateTime colonAt = hour.plusMinutes(7);
    if (!colonAt.isAfter(now)) {
      rows.add(
          new NoiseReading(
              COLON_SENSOR,
              NoiseCalendar.hourOf(hour),
              null,
              new BigDecimal("70"),
              new BigDecimal("60"),
              1,
              NoiseSource.API,
              kst(colonAt.plusMinutes(1)),
              SensingFormat.COLON,
              kst(colonAt)));
    }
    if (!now.isBefore(DASH_UPLOAD) && hour.toLocalDate().equals(DAY)) {
      rows.add(
          new NoiseReading(
              DASH_SENSOR,
              NoiseCalendar.hourOf(hour),
              null,
              new BigDecimal("62"),
              new BigDecimal("56"),
              1,
              NoiseSource.API,
              kst(DASH_UPLOAD),
              SensingFormat.DASH,
              kst(hour)));
    }
    return rows;
  }

  private NoiseCollectScheduler collector() {
    SdotClientPort client = (hour, serials) -> provider(hour);
    return new NoiseCollectScheduler(
        new NoiseCollectorService(
            client,
            sdotSensorQueryPort,
            noiseReadingRepositoryPort,
            new MicrometerNoiseCollectionMetrics(new SimpleMeterRegistry()),
            clock,
            3,
            3,
            new NoiseReadingSelection(null)));
  }

  private NoiseGradeScheduler grader() {
    NoiseGradeScheduler scheduler = new NoiseGradeScheduler(gradeNoiseUseCase, clock);
    ReflectionTestUtils.setField(scheduler, "gradeDelayDays", 1);
    return scheduler;
  }

  private void runHourlyCollectsThroughMidnight(NoiseCollectScheduler collector) {
    for (LocalDateTime at = DAY.atTime(18, 25); !at.isAfter(DASH_UPLOAD.plusMinutes(5)); at = at.plusHours(1)) {
      clock.set(at);
      collector.collect();
    }
  }

  private int eveningCells(String serial) {
    return ownerJdbc.queryForObject(
        "SELECT count(*) FROM noise_reading WHERE sensor_serial = ? AND measured_hour >= ? AND measured_hour < ?",
        Integer.class,
        serial,
        NoiseCalendar.startOfHour(DAY, 18).atOffset(ZoneOffset.UTC),
        NoiseCalendar.startOfHour(DAY, 24).atOffset(ZoneOffset.UTC));
  }

  private Map<String, Object> grade() {
    return ownerJdbc.queryForMap(
        "SELECT grade, quality, filled_cells, expected_cells, dash_cells FROM noise_daily_grade "
            + "WHERE alley_id = 1 AND grade_date = ?",
        DAY);
  }

  @Test
  @DisplayName("00:20에 올라온 전날 대시 행을 00:35 재조회가 받아 00:50 등급에 18~21시 칸이 들어간다")
  void yesterdayRefetchFillsDashCellsBeforeGrading() {
    NoiseCollectScheduler collector = collector();
    runHourlyCollectsThroughMidnight(collector);

    assertThat(eveningCells(COLON_SENSOR)).isEqualTo(6);
    assertThat(eveningCells(DASH_SENSOR)).isEqualTo(2);

    clock.set(DAY.plusDays(1).atTime(0, 35));
    collector.refetchYesterday();
    assertThat(eveningCells(DASH_SENSOR)).isEqualTo(6);

    clock.set(DAY.plusDays(1).atTime(0, 50));
    grader().gradeSettledDay();

    assertThat(grade())
        .containsEntry("filled_cells", 12)
        .containsEntry("expected_cells", 12)
        .containsEntry("dash_cells", 6)
        .containsEntry("quality", "A");
  }

  @Test
  @DisplayName("00:35 재조회가 실패해도 00:50에 있는 데이터로 등급을 확정한다")
  void failedRefetchStillGradesWithAvailableData() {
    NoiseCollectScheduler collector = collector();
    runHourlyCollectsThroughMidnight(collector);
    failRefetch = true;

    clock.set(DAY.plusDays(1).atTime(0, 35));
    collector.refetchYesterday();
    assertThat(eveningCells(DASH_SENSOR)).isEqualTo(2);

    clock.set(DAY.plusDays(1).atTime(0, 50));
    grader().gradeSettledDay();

    assertThat(grade())
        .containsEntry("filled_cells", 8)
        .containsEntry("dash_cells", 2)
        .containsEntry("quality", "B");
  }

  private static final class MutableClock extends Clock {

    private Instant instant = Instant.EPOCH;

    void set(LocalDateTime kstTime) {
      instant = kstTime.atZone(NoiseCalendar.ZONE).toInstant();
    }

    @Override
    public ZoneId getZone() {
      return NoiseCalendar.ZONE;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return Clock.fixed(instant, zone);
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }
}
