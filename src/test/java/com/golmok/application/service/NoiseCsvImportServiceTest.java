package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.in.ImportNoiseCsvUseCase;
import com.golmok.application.port.in.ImportNoiseCsvUseCase.GradeOptions;
import com.golmok.application.port.in.ImportNoiseCsvUseCase.ImportReport;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.NoiseTestData;
import com.golmok.support.SdotCsvFixture;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class NoiseCsvImportServiceTest extends IntegrationTestSupport {

  private static final List<String> ALLEY1 = List.of("OC3CL200048", "V02Q1940390");
  private static final List<String> ALLEY2 = List.of("V02Q1940562", "V02Q1940566");
  private static final List<String> ALL =
      List.of("OC3CL200048", "V02Q1940390", "V02Q1940562", "V02Q1940566");
  private static final GradeOptions AUTO = new GradeOptions(true, null, null);

  @Autowired ImportNoiseCsvUseCase importNoiseCsvUseCase;
  @TempDir Path dir;

  private final JdbcTemplate ownerJdbc = ownerJdbc();

  @BeforeEach
  void setUp() {
    NoiseTestData.reset(ownerJdbc);
    NoiseTestData.useOnlySensors(ownerJdbc, 1L, ALLEY1.toArray(String[]::new));
    ALLEY2.forEach(serial -> NoiseTestData.registerSensor(ownerJdbc, 2L, serial));
  }

  private static LocalDateTime at(String text) {
    return LocalDateTime.parse(text);
  }

  private long rows() {
    return ownerJdbc.queryForObject("SELECT count(*) FROM noise_reading", Long.class);
  }

  private long grades() {
    return ownerJdbc.queryForObject("SELECT count(*) FROM noise_daily_grade", Long.class);
  }

  @Test
  @DisplayName("V3 시드는 골목 2곳에 센서 4대를 좌표와 함께 넣는다")
  void seedRegistersFourSensorsAcrossTwoAlleys() {
    assertThat(
            ownerJdbc.queryForList(
                "SELECT serial FROM sdot_sensor WHERE latitude IS NOT NULL ORDER BY serial",
                String.class))
        .containsExactlyElementsOf(ALL);
  }

  @Test
  @DisplayName("모든 파일을 넣은 뒤 한 번만 등급을 매기고, 일부만 섞인 날짜와 파일 경계에 걸친 날짜를 구분한다")
  void gradesOnceAfterAllFiles() {
    Path first =
        SdotCsvFixture.create()
            .hours(ALL, at("2026-11-21T00:00"), at("2026-11-22T21:00"), "55")
            .colon("OC3CL200048", at("2026-11-10T19:00"), "70")
            .write(dir, "week1.csv");
    Path second =
        SdotCsvFixture.create()
            .hours(ALL, at("2026-11-22T21:00"), at("2026-11-24T00:00"), "55")
            .write(dir, "week2.csv");

    ImportReport report = importNoiseCsvUseCase.importFiles(List.of(first, second), AUTO);

    assertThat(report.gradedDates())
        .containsExactly(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 22), LocalDate.of(2026, 11, 23));
    assertThat(report.skippedDates())
        .containsEntry(LocalDate.of(2026, 11, 10), NoiseCsvImportService.PARTIAL_WINDOW)
        .containsEntry(LocalDate.of(2026, 11, 20), NoiseCsvImportService.PARTIAL_WINDOW)
        .hasSize(11);
    assertThat(report.newGrades()).hasSize(6);
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT filled_cells FROM noise_daily_grade WHERE alley_id = 1 AND grade_date = '2026-11-22'",
                Integer.class))
        .isEqualTo(12);
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT count(*) FROM noise_daily_grade WHERE grade_date = '2026-11-10'", Long.class))
        .isZero();
    assertThat(report.files().get(0).firstFullHour()).isNotNull();
    assertThat(report.alleys().get(1L).median()).isEqualByComparingTo("55.00");
    assertThat(report.alleys().get(1L).gradeDays()).isEqualTo(Map.of(3, 3));
  }

  @Test
  @DisplayName("grade-from, grade-to를 주면 자동 범위 대신 그 날짜만 매긴다")
  void explicitRangeWins() {
    Path file =
        SdotCsvFixture.create()
            .hours(ALL, at("2026-11-21T00:00"), at("2026-11-23T00:00"), "55")
            .colon("OC3CL200048", at("2026-11-10T19:00"), "70")
            .write(dir, "week.csv");

    ImportReport report =
        importNoiseCsvUseCase.importFiles(
            List.of(file), new GradeOptions(true, LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 10)));

    assertThat(report.gradedDates()).containsExactly(LocalDate.of(2026, 11, 10));
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT quality FROM noise_daily_grade WHERE alley_id = 1 AND grade_date = '2026-11-10'",
                String.class))
        .isEqualTo("C");
    assertThat(grades()).isEqualTo(2);
  }

  @Test
  @DisplayName("같은 파일을 다시 넣으면 행 수와 확정 등급이 그대로다")
  void reimportIsIdempotent() {
    Path file =
        SdotCsvFixture.create()
            .hours(ALL, at("2026-11-21T00:00"), at("2026-11-22T00:00"), "55")
            .write(dir, "week.csv");
    importNoiseCsvUseCase.importFiles(List.of(file), AUTO);
    long firstRows = rows();
    String firstGrades =
        ownerJdbc.queryForObject(
            "SELECT string_agg(alley_id || ':' || grade || ':' || window_avg, ',' ORDER BY alley_id) FROM noise_daily_grade",
            String.class);

    ImportReport again = importNoiseCsvUseCase.importFiles(List.of(file), AUTO);

    assertThat(firstRows).isEqualTo(96);
    assertThat(rows()).isEqualTo(firstRows);
    assertThat(again.skippedDates())
        .containsEntry(LocalDate.of(2026, 11, 21), NoiseCsvImportService.ALREADY_DECIDED);
    assertThat(again.newGrades()).isEmpty();
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT string_agg(alley_id || ':' || grade || ':' || window_avg, ',' ORDER BY alley_id) FROM noise_daily_grade",
                String.class))
        .isEqualTo(firstGrades);
  }

  @Test
  @DisplayName("대시 행은 콜론 행이 없는 칸만 채우고, 콜론과 겹친 대시 행은 이유별로 센다")
  void dashRowsFillOnlyEmptyCells() {
    LocalDateTime hour = at("2026-11-21T20:00");
    Path file =
        SdotCsvFixture.create()
            .colon("OC3CL200048", hour, "60")
            .dash("OC3CL200048", hour, "80", hour.plusHours(3))
            .dash("V02Q1940390", hour, "57", hour.plusHours(24).plusMinutes(29))
            .write(dir, "week.csv");

    ImportReport report = importNoiseCsvUseCase.importFiles(List.of(file), AUTO);

    assertThat(report.selectedRows()).isEqualTo(2);
    assertThat(report.droppedRows()).isEqualTo(Map.of("colon_duplicate", 1L));
    assertThat(
            ownerJdbc.queryForList(
                "SELECT sensor_serial || '/' || noise_avg || '/' || sensing_format FROM noise_reading ORDER BY sensor_serial",
                String.class))
        .containsExactly("OC3CL200048/60.00/COLON", "V02Q1940390/57.00/DASH");
  }

  @Test
  @DisplayName("백분위는 선형 보간으로 계산한다")
  void percentile() {
    List<BigDecimal> values =
        List.of(new BigDecimal("50"), new BigDecimal("52"), new BigDecimal("56"), new BigDecimal("60"));

    assertThat(NoiseCsvImportService.percentile(values, 0)).isEqualByComparingTo("50");
    assertThat(NoiseCsvImportService.percentile(values, 25)).isEqualByComparingTo("51.50");
    assertThat(NoiseCsvImportService.percentile(values, 50)).isEqualByComparingTo("54");
    assertThat(NoiseCsvImportService.percentile(values, 100)).isEqualByComparingTo("60");
  }
}
