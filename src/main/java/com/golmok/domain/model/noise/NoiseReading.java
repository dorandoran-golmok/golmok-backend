package com.golmok.domain.model.noise;

import com.golmok.domain.exception.InvalidNoiseReadingException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.regex.Pattern;

public record NoiseReading(
    String sensorSerial,
    Instant measuredHour,
    BigDecimal noiseMin,
    BigDecimal noiseMax,
    BigDecimal noiseAvg,
    int dataNo,
    NoiseSource source,
    Instant providerCollectedAt,
    SensingFormat format,
    Instant measuredAt) {

  private static final Pattern SERIAL = Pattern.compile("^[A-Z0-9]{6,20}$");
  private static final BigDecimal MAX_DB = new BigDecimal("200");

  public static final Comparator<NoiseReading> PRECEDENCE =
      Comparator.comparingInt((NoiseReading reading) -> reading.format().rank())
          .thenComparingInt(NoiseReading::dataNo)
          .thenComparing(
              NoiseReading::providerCollectedAt, Comparator.nullsFirst(Comparator.naturalOrder()));

  public NoiseReading {
    if (sensorSerial == null || !SERIAL.matcher(sensorSerial).matches()) {
      throw new InvalidNoiseReadingException("센서 시리얼 형식이 올바르지 않습니다.");
    }
    if (measuredHour == null || !NoiseCalendar.isWholeHour(measuredHour)) {
      throw new InvalidNoiseReadingException("측정 시각은 정시여야 합니다.");
    }
    if (dataNo != 1 && dataNo != 2) {
      throw new InvalidNoiseReadingException("DATA_NO는 1 또는 2여야 합니다: " + dataNo);
    }
    Objects.requireNonNull(source, "source");
    format = format == null ? SensingFormat.COLON : format;
    measuredAt = measuredAt == null ? measuredHour : measuredAt;
    if (measuredAt.isBefore(measuredHour) || !measuredAt.isBefore(measuredHour.plusSeconds(3600))) {
      throw new InvalidNoiseReadingException("측정 시각이 측정 시간 칸 밖입니다.");
    }
    requireRange(noiseMin);
    requireRange(noiseMax);
    requireRange(noiseAvg);
  }

  public NoiseReading(
      String sensorSerial,
      Instant measuredHour,
      BigDecimal noiseMin,
      BigDecimal noiseMax,
      BigDecimal noiseAvg,
      int dataNo,
      NoiseSource source,
      Instant providerCollectedAt) {
    this(
        sensorSerial,
        measuredHour,
        noiseMin,
        noiseMax,
        noiseAvg,
        dataNo,
        source,
        providerCollectedAt,
        SensingFormat.COLON,
        measuredHour);
  }

  public Duration uploadLag() {
    return providerCollectedAt == null ? null : Duration.between(measuredAt, providerCollectedAt);
  }

  public boolean hasAverage() {
    return noiseAvg != null;
  }

  public boolean takesPrecedenceOver(NoiseReading other) {
    return PRECEDENCE.compare(this, other) >= 0;
  }

  private static void requireRange(BigDecimal value) {
    if (value != null && (value.signum() < 0 || value.compareTo(MAX_DB) > 0)) {
      throw new InvalidNoiseReadingException("소음 값이 범위를 벗어났습니다: " + value);
    }
  }
}
