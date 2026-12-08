package com.golmok.domain.model.noise;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

public record HourlyNoise(Instant hour, BigDecimal avgNoise, BigDecimal maxNoise, int sensorCount) {

  public static List<HourlyNoise> aggregate(Collection<NoiseReading> readings, Set<String> sensors) {
    Map<Instant, List<NoiseReading>> byHour = new TreeMap<>();
    for (NoiseReading reading : NoiseReadings.latestPerSensorHour(readings, sensors)) {
      if (reading.hasAverage()) {
        byHour.computeIfAbsent(reading.measuredHour(), h -> new ArrayList<>()).add(reading);
      }
    }
    List<HourlyNoise> result = new ArrayList<>();
    byHour.forEach(
        (hour, values) -> {
          List<BigDecimal> maxes =
              values.stream().map(NoiseReading::noiseMax).filter(Objects::nonNull).toList();
          result.add(
              new HourlyNoise(
                  hour,
                  NoiseGradePolicy.mean(values.stream().map(NoiseReading::noiseAvg).toList()),
                  maxes.isEmpty() ? null : NoiseGradePolicy.mean(maxes),
                  values.size()));
        });
    return result;
  }
}
