package com.golmok.adapter.out.external;

import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import com.golmok.domain.model.noise.SensingFormat;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;

final class SdotValues {

  static final DateTimeFormatter HOUR_PREFIX = DateTimeFormatter.ofPattern("yyyy-MM-dd'_'HH");
  static final DateTimeFormatter HOUR_PREFIX_TIME =
      new DateTimeFormatterBuilder()
          .appendPattern("yyyy-MM-dd'_'HH")
          .parseDefaulting(ChronoField.MINUTE_OF_HOUR, 0)
          .toFormatter();

  private static final DateTimeFormatter SENSING_COLON =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'_'HH:mm:ss");
  private static final DateTimeFormatter SENSING_DASH =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'_'HH-mm-ss");
  private static final DateTimeFormatter COLLECTED =
      new DateTimeFormatterBuilder()
          .appendPattern("yyyy-MM-dd HH:mm:ss")
          .optionalStart()
          .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true)
          .optionalEnd()
          .toFormatter();

  private SdotValues() {}

  static LocalDateTime sensingTime(String value) {
    String text = trim(value);
    if (text == null || text.length() != 19 || text.charAt(10) != '_') {
      throw new IllegalArgumentException("센서 시간 형식이 아닙니다.");
    }
    return LocalDateTime.parse(text, text.charAt(13) == ':' ? SENSING_COLON : SENSING_DASH);
  }

  static SensingFormat format(String value) {
    String text = trim(value);
    return text != null && text.length() == 19 && text.charAt(13) == ':'
        ? SensingFormat.COLON
        : SensingFormat.DASH;
  }

  static Instant collectedAt(String value) {
    String text = trim(value);
    if (text == null) {
      return null;
    }
    return LocalDateTime.parse(text, COLLECTED)
        .atZone(NoiseCalendar.ZONE)
        .toInstant()
        .truncatedTo(ChronoUnit.MICROS);
  }

  static BigDecimal decimal(String value) {
    String text = trim(value);
    return text == null ? null : new BigDecimal(text);
  }

  static int dataNo(String value) {
    String text = trim(value);
    if (text == null) {
      throw new IllegalArgumentException("DATA_NO가 비어 있습니다.");
    }
    return Integer.parseInt(text);
  }

  static String trim(String value) {
    if (value == null) {
      return null;
    }
    String text = value.trim();
    return text.isEmpty() ? null : text;
  }

  static NoiseReading reading(
      String serial,
      String sensingTime,
      String max,
      String avg,
      String min,
      String collected,
      String dataNo,
      NoiseSource source) {
    LocalDateTime measured = sensingTime(sensingTime);
    return new NoiseReading(
        serial,
        NoiseCalendar.hourOf(measured),
        decimal(min),
        decimal(max),
        decimal(avg),
        dataNo(dataNo),
        source,
        collectedAt(collected),
        format(sensingTime),
        measured.atZone(NoiseCalendar.ZONE).toInstant());
  }
}
