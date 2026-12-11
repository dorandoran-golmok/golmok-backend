package com.golmok.domain.model.noise;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

public final class NoiseEnergy {

  public static final int SCALE = 2;

  private NoiseEnergy() {}

  public static double level(Collection<? extends Number> levels) {
    if (levels == null || levels.isEmpty()) {
      throw new IllegalArgumentException("평균할 소음 값이 없습니다.");
    }
    double energy = 0;
    for (Number value : levels) {
      energy += Math.pow(10, value.doubleValue() / 10);
    }
    return 10 * Math.log10(energy / levels.size());
  }

  public static BigDecimal rounded(double level) {
    return BigDecimal.valueOf(level).setScale(SCALE, RoundingMode.HALF_UP);
  }

  public static BigDecimal mean(Collection<? extends Number> levels) {
    return rounded(level(levels));
  }
}
