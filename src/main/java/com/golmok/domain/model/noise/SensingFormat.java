package com.golmok.domain.model.noise;

public enum SensingFormat {
  DASH,
  COLON;

  public int rank() {
    return this == COLON ? 2 : 1;
  }
}
