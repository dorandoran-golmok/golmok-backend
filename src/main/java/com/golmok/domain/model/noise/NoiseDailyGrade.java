package com.golmok.domain.model.noise;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

public record NoiseDailyGrade(
    long alleyId,
    LocalDate gradeDate,
    Integer grade,
    NoiseQuality quality,
    BigDecimal windowAvg,
    BigDecimal windowMax,
    int sensorCount,
    int hourCount,
    int filledCells,
    int expectedCells,
    Integer dashCells,
    String criteria,
    Instant decidedAt) {

  public boolean graded() {
    return grade != null;
  }

  public BigDecimal dashShare() {
    if (dashCells == null || filledCells == 0) {
      return null;
    }
    return BigDecimal.valueOf(dashCells)
        .divide(BigDecimal.valueOf(filledCells), 2, RoundingMode.HALF_UP);
  }
}
