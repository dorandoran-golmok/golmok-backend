package com.golmok.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.domain.model.noise.NoiseGradePolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class NoiseConfigTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(NoiseConfig.class)
          .withPropertyValues(
              "golmok.noise.window-start-hour=18",
              "golmok.noise.window-end-hour=24",
              "golmok.noise.quality-a=0.90",
              "golmok.noise.quality-b=0.60");

  @Test
  @DisplayName("등급 경계값이 비어 있으면 기동에 실패한다")
  void failsWithoutThresholds() {
    runner
        .withPropertyValues("golmok.noise.grade-thresholds=")
        .run(context -> assertThat(context).hasFailed());
    runner.run(context -> assertThat(context).hasFailed());
  }

  @Test
  @DisplayName("경계값 4개가 있으면 정책을 만든다")
  void createsPolicy() {
    runner
        .withPropertyValues("golmok.noise.grade-thresholds=50,55,60,65")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertThat(context.getBean(NoiseGradePolicy.class).criteria())
                  .isEqualTo("window=18-24;grades=50,55,60,65;quality=0.90,0.60;avg=energy");
            });
  }
}
