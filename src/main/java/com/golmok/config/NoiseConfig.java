package com.golmok.config;

import com.golmok.domain.model.noise.NoiseGradePolicy;
import com.golmok.domain.model.noise.NoiseReadingSelection;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(NoiseProperties.class)
public class NoiseConfig {

  @Bean
  public NoiseGradePolicy noiseGradePolicy(NoiseProperties properties) {
    if (properties.gradeThresholds() == null || properties.gradeThresholds().isEmpty()) {
      throw new IllegalStateException(
          "golmok.noise.grade-thresholds(NOISE_GRADE_THRESHOLDS)가 비어 있습니다. 등급 경계값 4개를 설정해야 합니다.");
    }
    if (properties.windowStartHour() == null
        || properties.windowEndHour() == null
        || properties.qualityA() == null
        || properties.qualityB() == null) {
      throw new IllegalStateException("golmok.noise 기준 시간대와 품질 경계값을 설정해야 합니다.");
    }
    return new NoiseGradePolicy(
        properties.windowStartHour(),
        properties.windowEndHour(),
        properties.gradeThresholds(),
        properties.qualityA(),
        properties.qualityB());
  }

  @Bean
  public NoiseReadingSelection noiseReadingSelection(NoiseProperties properties) {
    return new NoiseReadingSelection(properties.dashMaxLag());
  }
}
