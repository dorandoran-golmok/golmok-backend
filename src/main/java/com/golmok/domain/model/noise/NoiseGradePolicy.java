package com.golmok.domain.model.noise;

import com.golmok.domain.exception.InvalidNoiseQueryException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class NoiseGradePolicy {

  public static final int GRADE_LEVELS = 5;
  private static final int SCALE = 2;

  private final int windowStartHour;
  private final int windowEndHour;
  private final List<BigDecimal> gradeThresholds;
  private final BigDecimal qualityA;
  private final BigDecimal qualityB;

  public NoiseGradePolicy(
      int windowStartHour,
      int windowEndHour,
      List<BigDecimal> gradeThresholds,
      BigDecimal qualityA,
      BigDecimal qualityB) {
    if (windowStartHour < 0 || windowEndHour > 24 || windowStartHour >= windowEndHour) {
      throw new IllegalArgumentException("기준 시간대는 0 ≤ 시작 < 종료 ≤ 24 여야 합니다.");
    }
    if (gradeThresholds == null || gradeThresholds.size() != GRADE_LEVELS - 1) {
      throw new IllegalArgumentException("등급 경계값은 " + (GRADE_LEVELS - 1) + "개여야 합니다.");
    }
    for (int i = 1; i < gradeThresholds.size(); i++) {
      if (gradeThresholds.get(i - 1).compareTo(gradeThresholds.get(i)) >= 0) {
        throw new IllegalArgumentException("등급 경계값은 오름차순이어야 합니다.");
      }
    }
    if (qualityA == null
        || qualityB == null
        || qualityB.signum() <= 0
        || qualityA.compareTo(qualityB) <= 0
        || qualityA.compareTo(BigDecimal.ONE) > 0) {
      throw new IllegalArgumentException("품질 경계값은 0 < B < A ≤ 1 이어야 합니다.");
    }
    this.windowStartHour = windowStartHour;
    this.windowEndHour = windowEndHour;
    this.gradeThresholds = List.copyOf(gradeThresholds);
    this.qualityA = qualityA;
    this.qualityB = qualityB;
  }

  public Instant windowStart(LocalDate date) {
    return NoiseCalendar.startOfHour(date, windowStartHour);
  }

  public Instant windowEnd(LocalDate date) {
    return NoiseCalendar.startOfHour(date, windowEndHour);
  }

  public int windowHours() {
    return windowEndHour - windowStartHour;
  }

  public int windowStartHour() {
    return windowStartHour;
  }

  public int windowEndHour() {
    return windowEndHour;
  }

  public String criteria() {
    return "window="
        + windowStartHour
        + "-"
        + windowEndHour
        + ";grades="
        + gradeThresholds.stream().map(BigDecimal::toPlainString).collect(Collectors.joining(","))
        + ";quality="
        + qualityA.toPlainString()
        + ","
        + qualityB.toPlainString();
  }

  public int gradeOf(BigDecimal average) {
    int grade = 1;
    for (BigDecimal threshold : gradeThresholds) {
      if (average.compareTo(threshold) >= 0) {
        grade++;
      }
    }
    return grade;
  }

  public NoiseQuality qualityOf(int filledCells, int expectedCells) {
    if (expectedCells <= 0 || filledCells <= 0) {
      return NoiseQuality.C;
    }
    BigDecimal ratio =
        BigDecimal.valueOf(filledCells).divide(BigDecimal.valueOf(expectedCells), 6, RoundingMode.HALF_UP);
    if (ratio.compareTo(qualityA) >= 0) {
      return NoiseQuality.A;
    }
    if (ratio.compareTo(qualityB) >= 0) {
      return NoiseQuality.B;
    }
    return NoiseQuality.C;
  }

  public NoiseDailyGrade evaluate(
      long alleyId,
      LocalDate date,
      Set<String> sensors,
      Collection<NoiseReading> readings,
      Instant decidedAt) {
    if (date == null || sensors == null || readings == null || decidedAt == null) {
      throw new InvalidNoiseQueryException("등급 계산 입력이 비어 있습니다.");
    }
    Instant start = windowStart(date);
    Instant end = windowEnd(date);
    Map<Instant, List<BigDecimal>> averagesByHour = new HashMap<>();
    Set<String> sensorsWithData = new HashSet<>();
    BigDecimal max = null;
    int filled = 0;
    for (NoiseReading reading : NoiseReadings.latestPerSensorHour(readings, sensors)) {
      Instant hour = reading.measuredHour();
      if (hour.isBefore(start) || !hour.isBefore(end) || !reading.hasAverage()) {
        continue;
      }
      filled++;
      sensorsWithData.add(reading.sensorSerial());
      averagesByHour.computeIfAbsent(hour, h -> new ArrayList<>()).add(reading.noiseAvg());
      BigDecimal candidate = reading.noiseMax() != null ? reading.noiseMax() : reading.noiseAvg();
      max = max == null || candidate.compareTo(max) > 0 ? candidate : max;
    }
    int expected = sensors.size() * windowHours();
    if (filled == 0) {
      return new NoiseDailyGrade(
          alleyId, date, null, NoiseQuality.C, null, null, 0, 0, 0, expected, criteria(), decidedAt);
    }
    BigDecimal average =
        mean(averagesByHour.values().stream().map(NoiseGradePolicy::mean).toList());
    return new NoiseDailyGrade(
        alleyId,
        date,
        gradeOf(average),
        qualityOf(filled, expected),
        average,
        max.setScale(SCALE, RoundingMode.HALF_UP),
        sensorsWithData.size(),
        averagesByHour.size(),
        filled,
        expected,
        criteria(),
        decidedAt);
  }

  public static BigDecimal mean(List<BigDecimal> values) {
    BigDecimal sum = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    return sum.divide(BigDecimal.valueOf(values.size()), SCALE, RoundingMode.HALF_UP);
  }
}
