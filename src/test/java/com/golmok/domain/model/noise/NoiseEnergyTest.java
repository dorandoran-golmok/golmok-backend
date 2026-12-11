package com.golmok.domain.model.noise;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class NoiseEnergyTest {

  @Test
  void energyMeanIsDominatedByLouderLevel() {
    assertThat(NoiseEnergy.mean(List.of(new BigDecimal("61"), new BigDecimal("44"))))
        .isEqualByComparingTo("58.08");
  }

  @Test
  void equalLevelsStayTheSame() {
    assertThat(NoiseEnergy.mean(List.of(55, 55, 55))).isEqualByComparingTo("55.00");
  }

  @Test
  void doublingEnergyAddsAboutThreeDecibels() {
    assertThat(NoiseEnergy.level(List.of(60, 0)) + 3.0103)
        .isCloseTo(60, org.assertj.core.data.Offset.offset(0.001));
  }

  @Test
  void roundsOnlyAtTheEnd() {
    double hourA = NoiseEnergy.level(List.of(new BigDecimal("50.004"), new BigDecimal("50.004")));
    double hourB = NoiseEnergy.level(List.of(new BigDecimal("50.004")));

    assertThat(NoiseEnergy.rounded(NoiseEnergy.level(List.of(hourA, hourB))))
        .isEqualByComparingTo("50.00");
  }

  @Test
  void emptyInputIsRejected() {
    assertThatThrownBy(() -> NoiseEnergy.level(List.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
