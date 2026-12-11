package com.golmok.domain.model.noise;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public record SensorHourlyNoise(
    String serial, Instant hour, BigDecimal avgNoise, BigDecimal maxNoise, SensingFormat format) {

  public static List<SensorHourlyNoise> of(Collection<NoiseReading> readings, Set<String> sensors) {
    return NoiseReadings.latestPerSensorHour(readings, sensors).stream()
        .filter(NoiseReading::hasAverage)
        .map(
            reading ->
                new SensorHourlyNoise(
                    reading.sensorSerial(),
                    reading.measuredHour(),
                    reading.noiseAvg(),
                    reading.noiseMax(),
                    reading.format()))
        .sorted(
            Comparator.comparing(SensorHourlyNoise::hour).thenComparing(SensorHourlyNoise::serial))
        .toList();
  }
}
