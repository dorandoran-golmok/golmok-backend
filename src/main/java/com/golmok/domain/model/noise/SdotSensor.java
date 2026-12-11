package com.golmok.domain.model.noise;

import java.math.BigDecimal;

public record SdotSensor(
    String serial,
    String locationName,
    BigDecimal latitude,
    BigDecimal longitude,
    boolean active,
    String notice) {}
