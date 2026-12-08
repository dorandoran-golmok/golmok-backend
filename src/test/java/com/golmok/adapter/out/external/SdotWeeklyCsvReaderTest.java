package com.golmok.adapter.out.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SdotWeeklyCsvReaderTest {

  private static final Path SAMPLE = Path.of("src/test/resources/sdot/sample_week.csv");

  private final SdotWeeklyCsvReader reader = new SdotWeeklyCsvReader();

  @Test
  void readsOnlyRegisteredSensorsByColumnIndex() {
    List<NoiseReading> readings = new ArrayList<>();

    var stats = reader.read(SAMPLE, Set.of("OC3CL200048", "V02Q1940562"), 100, readings::addAll);

    assertThat(stats.totalRows()).isEqualTo(199);
    assertThat(stats.matchedRows()).isEqualTo(1);
    assertThat(stats.invalidRows()).isZero();
    NoiseReading reading = readings.get(0);
    assertThat(reading.sensorSerial()).isEqualTo("OC3CL200048");
    assertThat(reading.measuredHour())
        .isEqualTo(NoiseCalendar.startOfHour(LocalDate.of(2026, 11, 23), 0));
    assertThat(reading.noiseMax()).isEqualByComparingTo("60");
    assertThat(reading.noiseAvg()).isEqualByComparingTo("56");
    assertThat(reading.noiseMin()).isEqualByComparingTo("52");
    assertThat(reading.dataNo()).isEqualTo(1);
    assertThat(reading.source()).isEqualTo(NoiseSource.CSV);
  }

  @Test
  void emptyNoiseCellsBecomeNull() {
    List<NoiseReading> readings = new ArrayList<>();

    reader.read(
        SAMPLE,
        Set.of(
            "OC3CL200041",
            "OC3CL200127",
            "OC3CL200181",
            "OC3CL200182",
            "OC3CL200192",
            "OC3CL200194"),
        2,
        readings::addAll);

    assertThat(readings).hasSize(6);
    assertThat(readings)
        .allSatisfy(
            reading -> {
              assertThat(reading.noiseAvg()).isNull();
              assertThat(reading.noiseMax()).isNull();
              assertThat(reading.noiseMin()).isNull();
              assertThat(reading.hasAverage()).isFalse();
            });
  }

  @Test
  void deliversInBatches() {
    List<Integer> sizes = new ArrayList<>();

    reader.read(
        SAMPLE,
        Set.of("OC3CL200041", "OC3CL200127", "OC3CL200181", "OC3CL200182", "OC3CL200192"),
        2,
        batch -> sizes.add(batch.size()));

    assertThat(sizes).containsExactly(2, 2, 1);
  }

  @Test
  void failsWhenHeaderAtUsedIndexDiffers(@TempDir Path dir) throws IOException {
    List<String> lines = Files.readAllLines(SAMPLE, SdotWeeklyCsvReader.CP949);
    String[] header = lines.get(0).split(",", -1);
    header[SdotWeeklyCsvReader.AVG_NOISE] = "평균 진동";
    lines.set(0, String.join(",", header));
    Path broken = dir.resolve("broken.csv");
    Files.write(broken, lines, SdotWeeklyCsvReader.CP949);

    assertThatThrownBy(() -> reader.read(broken, Set.of("OC3CL200048"), 10, batch -> {}))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("평균 소음");
  }

  @Test
  void failsWhenColumnCountDiffers(@TempDir Path dir) throws IOException {
    Path broken = dir.resolve("short.csv");
    Files.write(broken, List.of("모델명,시리얼,센서 시간"), SdotWeeklyCsvReader.CP949);

    assertThatThrownBy(() -> reader.read(broken, Set.of("OC3CL200048"), 10, batch -> {}))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("컬럼 수");
  }

  @Test
  void decimalValuesAreKept() {
    assertThat(SdotValues.decimal("44.")).isEqualByComparingTo(new BigDecimal("44"));
  }
}
