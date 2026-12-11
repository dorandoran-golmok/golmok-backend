package com.golmok.adapter.out.metrics;

import com.golmok.application.port.out.NoiseCollectionMetricsPort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

@Component
public class MicrometerNoiseCollectionMetrics implements NoiseCollectionMetricsPort {

  private final MeterRegistry registry;
  private final Counter fetchSuccess;
  private final Counter saved;
  private final Map<String, AtomicLong> lastMeasured = new ConcurrentHashMap<>();

  public MicrometerNoiseCollectionMetrics(MeterRegistry registry) {
    this.registry = registry;
    this.fetchSuccess =
        Counter.builder("golmok.sdot.fetch").tag("result", "success").register(registry);
    this.saved = Counter.builder("golmok.sdot.readings.saved").register(registry);
  }

  @Override
  public void fetchSucceeded() {
    fetchSuccess.increment();
  }

  @Override
  public void fetchFailed(String reason) {
    Counter.builder("golmok.sdot.fetch")
        .tag("result", "failure")
        .tag("reason", reason)
        .register(registry)
        .increment();
  }

  @Override
  public void saved(int count) {
    saved.increment(count);
  }

  @Override
  public void dropped(String reason, long count) {
    Counter.builder("golmok.sdot.readings.dropped")
        .tag("reason", reason)
        .register(registry)
        .increment(count);
  }

  @Override
  public void lastMeasured(String serial, Instant measuredHour) {
    AtomicLong holder =
        lastMeasured.computeIfAbsent(
            serial,
            key -> {
              AtomicLong value = new AtomicLong();
              Gauge.builder("golmok.sdot.sensor.last.measured", value, AtomicLong::get)
                  .strongReference(true)
                  .tag("serial", key)
                  .baseUnit("seconds")
                  .register(registry);
              return value;
            });
    holder.accumulateAndGet(measuredHour.getEpochSecond(), Math::max);
  }
}
