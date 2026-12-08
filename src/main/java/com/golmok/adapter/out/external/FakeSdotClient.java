package com.golmok.adapter.out.external;

import com.golmok.application.port.out.SdotClientPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public class FakeSdotClient implements SdotClientPort {

  private final Clock clock;

  public FakeSdotClient(Clock clock) {
    this.clock = clock;
  }

  @Override
  public List<NoiseReading> fetchHour(LocalDateTime sensingHour, Set<String> serials) {
    Instant hour = NoiseCalendar.hourOf(sensingHour);
    if (hour.isAfter(clock.instant())) {
      return List.of();
    }
    List<NoiseReading> readings = new ArrayList<>();
    for (String serial : new TreeSet<>(serials)) {
      int base = 45 + Math.floorMod(serial.hashCode(), 6);
      int evening = sensingHour.getHour() >= 18 ? 8 : (sensingHour.getHour() < 6 ? -5 : 0);
      int avg = base + evening;
      readings.add(
          new NoiseReading(
              serial,
              hour,
              BigDecimal.valueOf(avg - 4L),
              BigDecimal.valueOf(avg + 6L),
              BigDecimal.valueOf(avg),
              1,
              NoiseSource.FAKE,
              hour.plusSeconds(7 * 60 + 30)));
    }
    return readings;
  }
}
