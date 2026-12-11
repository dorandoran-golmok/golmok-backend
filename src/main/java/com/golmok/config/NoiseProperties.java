package com.golmok.config;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "golmok.noise")
public record NoiseProperties(
    Integer windowStartHour,
    Integer windowEndHour,
    List<BigDecimal> gradeThresholds,
    BigDecimal qualityA,
    BigDecimal qualityB,
    Duration dashMaxLag) {}
