package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.in.ImportNoiseCsvUseCase;
import com.golmok.application.port.in.ImportNoiseCsvUseCase.ImportResult;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.NoiseTestData;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class NoiseCsvImportServiceTest extends IntegrationTestSupport {

  private static final Path SAMPLE = Path.of("src/test/resources/sdot/sample_week.csv");

  @Autowired ImportNoiseCsvUseCase importNoiseCsvUseCase;

  private final JdbcTemplate ownerJdbc = ownerJdbc();

  @BeforeEach
  void setUp() {
    NoiseTestData.reset(ownerJdbc);
    NoiseTestData.useOnlySensors(ownerJdbc, 1L, "OC3CL200048", "V02Q1940390");
    NoiseTestData.registerSensor(ownerJdbc, 2L, "V02Q1940562");
    NoiseTestData.registerSensor(ownerJdbc, 2L, "V02Q1940566");
  }

  @Test
  void seedRegistersFourSensorsAcrossTwoAlleys() {
    List<String> serials =
        ownerJdbc.queryForList(
            "SELECT serial FROM sdot_sensor WHERE latitude IS NOT NULL ORDER BY serial",
            String.class);

    assertThat(serials)
        .containsExactly("OC3CL200048", "V02Q1940390", "V02Q1940562", "V02Q1940566");
  }

  @Test
  void importsRegisteredSensorsAndReportsCoverage() {
    ImportResult result = importNoiseCsvUseCase.importFile(SAMPLE, true);

    assertThat(result.fileName()).isEqualTo("sample_week.csv");
    assertThat(result.totalRows()).isEqualTo(199);
    assertThat(result.matchedRows()).isEqualTo(1);
    assertThat(result.savedRows()).isEqualTo(1);
    assertThat(result.firstHour())
        .isEqualTo(NoiseCalendar.startOfHour(LocalDate.of(2026, 11, 23), 0));
    assertThat(result.sensors()).containsOnlyKeys(
        "OC3CL200048", "V02Q1940390", "V02Q1940562", "V02Q1940566");
    assertThat(result.sensors().get("OC3CL200048").hoursWithValue()).isEqualTo(1);
    assertThat(result.sensors().get("V02Q1940390").missingHours()).isEqualTo(1);
    assertThat(result.grades()).isEmpty();
  }

  @Test
  void reimportingSameFileKeepsRowCount() {
    importNoiseCsvUseCase.importFile(SAMPLE, false);
    Integer first = ownerJdbc.queryForObject("SELECT count(*) FROM noise_reading", Integer.class);
    String firstAvg =
        ownerJdbc.queryForObject(
            "SELECT noise_avg::text FROM noise_reading WHERE sensor_serial = 'OC3CL200048'",
            String.class);

    importNoiseCsvUseCase.importFile(SAMPLE, false);
    Integer second = ownerJdbc.queryForObject("SELECT count(*) FROM noise_reading", Integer.class);

    assertThat(first).isEqualTo(1);
    assertThat(second).isEqualTo(first);
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT noise_avg::text FROM noise_reading WHERE sensor_serial = 'OC3CL200048'",
                String.class))
        .isEqualTo(firstAvg);
  }
}
