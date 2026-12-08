package com.golmok.domain.model.noise;

import java.math.BigDecimal;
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
    String criteria,
    Instant decidedAt) {

  public boolean graded() {
    return grade != null;
  }
}
