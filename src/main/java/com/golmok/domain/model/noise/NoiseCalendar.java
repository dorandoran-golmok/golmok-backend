package com.golmok.domain.model.noise;

import com.golmok.domain.model.LedgerCalendar;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

public final class NoiseCalendar {

  public static final ZoneId ZONE = LedgerCalendar.ZONE;

  private NoiseCalendar() {}

  public static Instant hourOf(LocalDateTime localTime) {
    return localTime.truncatedTo(ChronoUnit.HOURS).atZone(ZONE).toInstant();
  }

  public static Instant startOfHour(LocalDate date, int hour) {
    return date.atStartOfDay(ZONE).plusHours(hour).toInstant();
  }

  public static LocalDateTime localHour(Instant measuredHour) {
    return LocalDateTime.ofInstant(measuredHour, ZONE);
  }

  public static boolean isWholeHour(Instant instant) {
    return instant.getEpochSecond() % 3600 == 0 && instant.getNano() == 0;
  }
}
