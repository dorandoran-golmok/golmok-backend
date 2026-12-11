package com.golmok.domain.model.noise;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NoiseReadingSelection {

  public enum DropReason {
    COLON_DUPLICATE("colon_duplicate"),
    TOO_LATE("too_late"),
    SUPERSEDED("superseded"),
    UNREGISTERED("unregistered");

    private final String code;

    DropReason(String code) {
      this.code = code;
    }

    public String code() {
      return code;
    }
  }

  public record Result(List<NoiseReading> kept, Map<DropReason, Long> dropped) {

    public long droppedTotal() {
      return dropped.values().stream().mapToLong(Long::longValue).sum();
    }
  }

  private final Duration dashMaxLag;

  public NoiseReadingSelection(Duration dashMaxLag) {
    if (dashMaxLag != null && (dashMaxLag.isNegative() || dashMaxLag.isZero())) {
      throw new IllegalArgumentException("대시 행 지연 상한은 0보다 커야 합니다.");
    }
    this.dashMaxLag = dashMaxLag;
  }

  public Duration dashMaxLag() {
    return dashMaxLag;
  }

  public Result select(Collection<NoiseReading> readings, Set<String> registeredSerials) {
    Map<DropReason, Long> dropped = new EnumMap<>(DropReason.class);
    Map<Key, Boolean> hasColon = new HashMap<>();
    for (NoiseReading reading : readings) {
      if (reading.format() == SensingFormat.COLON) {
        hasColon.put(Key.of(reading), true);
      }
    }
    Map<Key, NoiseReading> best = new LinkedHashMap<>();
    for (NoiseReading reading : readings) {
      if (!registeredSerials.contains(reading.sensorSerial())) {
        count(dropped, DropReason.UNREGISTERED);
        continue;
      }
      Key key = Key.of(reading);
      if (reading.format() == SensingFormat.DASH) {
        if (hasColon.containsKey(key)) {
          count(dropped, DropReason.COLON_DUPLICATE);
          continue;
        }
        if (tooLate(reading)) {
          count(dropped, DropReason.TOO_LATE);
          continue;
        }
      }
      NoiseReading current = best.get(key);
      if (current == null) {
        best.put(key, reading);
      } else {
        count(dropped, DropReason.SUPERSEDED);
        if (reading.takesPrecedenceOver(current)) {
          best.put(key, reading);
        }
      }
    }
    return new Result(new ArrayList<>(best.values()), dropped);
  }

  private boolean tooLate(NoiseReading reading) {
    if (dashMaxLag == null) {
      return false;
    }
    Duration lag = reading.uploadLag();
    return lag == null || lag.compareTo(dashMaxLag) > 0;
  }

  private static void count(Map<DropReason, Long> dropped, DropReason reason) {
    dropped.merge(reason, 1L, Long::sum);
  }

  private record Key(String serial, Instant hour) {

    static Key of(NoiseReading reading) {
      return new Key(reading.sensorSerial(), reading.measuredHour());
    }
  }
}
