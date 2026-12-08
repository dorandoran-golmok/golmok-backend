package com.golmok.domain.model.noise;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NoiseReadings {

  private NoiseReadings() {}

  public static List<NoiseReading> latestPerSensorHour(
      Collection<NoiseReading> readings, Set<String> registeredSerials) {
    Map<Key, NoiseReading> best = new LinkedHashMap<>();
    for (NoiseReading reading : readings) {
      if (!registeredSerials.contains(reading.sensorSerial())) {
        continue;
      }
      best.merge(
          new Key(reading.sensorSerial(), reading.measuredHour()),
          reading,
          (current, candidate) -> candidate.takesPrecedenceOver(current) ? candidate : current);
    }
    return new ArrayList<>(best.values());
  }

  private record Key(String serial, Instant hour) {}
}
