package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.adapter.in.scheduler.NoiseGradeScheduler;
import com.golmok.application.port.in.GradeNoiseUseCase;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseDailyGrade;
import com.golmok.domain.model.noise.NoiseQuality;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.NoiseTestData;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.core.env.Environment;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;

class NoiseGradeServiceTest extends IntegrationTestSupport {

  private static final LocalDate DATE = LocalDate.parse("2026-11-23");
  private static final String A = "GRADETESTA01";
  private static final String B = "GRADETESTB01";

  @Autowired GradeNoiseUseCase gradeNoiseUseCase;
  @Autowired NoiseReadingRepositoryPort noiseReadingRepositoryPort;

  private final JdbcTemplate ownerJdbc = ownerJdbc();

  @BeforeEach
  void setUp() {
    NoiseTestData.reset(ownerJdbc);
    NoiseTestData.useOnlySensors(ownerJdbc, 1L, A, B);
  }

  private static NoiseReading reading(String serial, int hour, String avg, int dataNo) {
    return new NoiseReading(
        serial,
        NoiseCalendar.startOfHour(DATE, hour),
        null,
        new BigDecimal(avg),
        new BigDecimal(avg),
        dataNo,
        NoiseSource.CSV,
        null);
  }

  private void fillWindow(String avg) {
    List<NoiseReading> readings = new ArrayList<>();
    for (int hour = 18; hour < 24; hour++) {
      readings.add(reading(A, hour, avg, 1));
      readings.add(reading(B, hour, avg, 1));
    }
    noiseReadingRepositoryPort.upsertAll(readings);
  }

  @Test
  @DisplayName("등급을 확정하고 다시 실행해도 처음 값을 유지한다")
  void gradeIsDecidedOnce() {
    fillWindow("57");

    NoiseDailyGrade first = gradeNoiseUseCase.gradeDay(DATE).get(0);
    fillWindow("70");
    NoiseDailyGrade again = gradeNoiseUseCase.gradeDay(DATE).get(0);

    assertThat(first.grade()).isEqualTo(3);
    assertThat(first.quality()).isEqualTo(NoiseQuality.A);
    assertThat(again).isEqualTo(first);
    assertThat(ownerJdbc.queryForObject("SELECT count(*) FROM noise_daily_grade", Long.class))
        .isEqualTo(1L);
  }

  @Test
  @DisplayName("확정 뒤 DATA_NO 2 보정값이 들어와도 등급은 그대로이고 시간별 값만 바뀐다")
  void correctionAfterDecisionKeepsGrade() {
    fillWindow("52");
    NoiseDailyGrade decided = gradeNoiseUseCase.gradeDay(DATE).get(0);

    List<NoiseReading> corrections = new ArrayList<>();
    for (int hour = 18; hour < 24; hour++) {
      corrections.add(reading(A, hour, "80", 2));
    }
    noiseReadingRepositoryPort.upsertAll(corrections);

    assertThat(gradeNoiseUseCase.gradeDay(DATE).get(0).grade()).isEqualTo(decided.grade()).isEqualTo(2);
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT count(*) FROM noise_reading WHERE data_no = 2 AND noise_avg = 80", Long.class))
        .isEqualTo(6L);
  }

  @Test
  @DisplayName("데이터가 없는 날은 grade 없이 품질 C로 남는다")
  void emptyDay() {
    NoiseDailyGrade grade = gradeNoiseUseCase.gradeDay(DATE).get(0);

    assertThat(grade.grade()).isNull();
    assertThat(grade.quality()).isEqualTo(NoiseQuality.C);
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT grade IS NULL AND quality = 'C' FROM noise_daily_grade", Boolean.class))
        .isTrue();
  }

  @Test
  @DisplayName("설정상 00:35 전날 재조회 뒤 00:50 KST에 전날 등급을 확정하고, 00:05에는 그제를 재조회한다")
  void schedule(@Autowired Environment environment) throws Exception {
    Scheduled scheduled =
        NoiseGradeScheduler.class.getMethod("gradeSettledDay").getAnnotation(Scheduled.class);
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
    assertThat(environment.getProperty("golmok.noise.grade-cron")).isEqualTo("0 50 0 * * *");
    assertThat(environment.getProperty("golmok.noise.grade-delay-days")).isEqualTo("1");
    assertThat(environment.getProperty("golmok.sdot.collector.yesterday-cron")).isEqualTo("0 35 0 * * *");
    assertThat(environment.getProperty("golmok.sdot.collector.refetch-cron")).isEqualTo("0 5 0 * * *");
  }
}
