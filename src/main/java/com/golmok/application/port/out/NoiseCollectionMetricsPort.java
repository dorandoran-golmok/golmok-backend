package com.golmok.application.port.out;

import java.time.Instant;

public interface NoiseCollectionMetricsPort {

  void fetchSucceeded();

  void fetchFailed(String reason);

  void saved(int count);

  void lastMeasured(String serial, Instant measuredHour);
}
