package com.golmok.application.service;

import com.golmok.application.port.in.CollectNoiseUseCase;
import com.golmok.application.port.out.NoiseCollectionMetricsPort;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.application.port.out.SdotClientException;
import com.golmok.application.port.out.SdotClientPort;
import com.golmok.application.port.out.SdotSensorQueryPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseReadings;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class NoiseCollectorService implements CollectNoiseUseCase {

  private final SdotClientPort sdotClientPort;
  private final SdotSensorQueryPort sdotSensorQueryPort;
  private final NoiseReadingRepositoryPort noiseReadingRepositoryPort;
  private final NoiseCollectionMetricsPort metrics;
  private final Clock clock;
  private final int lookbackHours;
  private final int maxPasses;

  public NoiseCollectorService(
      SdotClientPort sdotClientPort,
      SdotSensorQueryPort sdotSensorQueryPort,
      NoiseReadingRepositoryPort noiseReadingRepositoryPort,
      NoiseCollectionMetricsPort metrics,
      Clock clock,
      @Value("${golmok.sdot.lookback-hours:3}") int lookbackHours,
      @Value("${golmok.sdot.max-passes:3}") int maxPasses) {
    if (lookbackHours < 1 || maxPasses < 1) {
      throw new IllegalArgumentException("lookback-hours와 max-passes는 1 이상이어야 합니다.");
    }
    this.sdotClientPort = sdotClientPort;
    this.sdotSensorQueryPort = sdotSensorQueryPort;
    this.noiseReadingRepositoryPort = noiseReadingRepositoryPort;
    this.metrics = metrics;
    this.clock = clock;
    this.lookbackHours = lookbackHours;
    this.maxPasses = maxPasses;
  }

  @Override
  public CollectionResult collectRecent() {
    LocalDateTime current =
        LocalDateTime.now(clock.withZone(NoiseCalendar.ZONE)).truncatedTo(ChronoUnit.HOURS);
    List<LocalDateTime> hours = new ArrayList<>();
    for (int i = 0; i < lookbackHours; i++) {
      hours.add(current.minusHours(i));
    }
    return collectHours(hours);
  }

  @Override
  public CollectionResult collectHours(List<LocalDateTime> sensingHours) {
    Set<String> serials = sdotSensorQueryPort.registeredSerials();
    if (serials.isEmpty()) {
      log.warn("S-DoT 수집 건너뜀: 골목에 연결된 센서가 없습니다.");
      return new CollectionResult(0, 0, 0, 0);
    }
    int failed = 0;
    int fetched = 0;
    int saved = 0;
    for (LocalDateTime hour : sensingHours) {
      try {
        List<NoiseReading> readings = fetchUntilCovered(hour.truncatedTo(ChronoUnit.HOURS), serials);
        fetched += readings.size();
        saved += noiseReadingRepositoryPort.upsertAll(readings);
        readings.stream()
            .filter(NoiseReading::hasAverage)
            .forEach(reading -> metrics.lastMeasured(reading.sensorSerial(), reading.measuredHour()));
      } catch (SdotClientException e) {
        failed++;
        metrics.fetchFailed(e.reason());
        log.warn("S-DoT 수집 실패 hour={} reason={} detail={}", hour, e.reason(), e.getMessage());
      } catch (RuntimeException e) {
        failed++;
        metrics.fetchFailed("unexpected");
        log.warn("S-DoT 수집 실패 hour={} error={}", hour, e.getClass().getSimpleName());
      }
    }
    metrics.saved(saved);
    log.info(
        "S-DoT 수집 완료 hours={} failed={} fetched={} saved={}",
        sensingHours.size(),
        failed,
        fetched,
        saved);
    return new CollectionResult(sensingHours.size(), failed, fetched, saved);
  }

  private List<NoiseReading> fetchUntilCovered(LocalDateTime hour, Set<String> serials) {
    List<NoiseReading> collected = new ArrayList<>();
    for (int pass = 1; pass <= maxPasses; pass++) {
      collected.addAll(sdotClientPort.fetchHour(hour, serials));
      metrics.fetchSucceeded();
      Set<String> covered = new HashSet<>();
      collected.forEach(reading -> covered.add(reading.sensorSerial()));
      if (covered.containsAll(serials)) {
        break;
      }
    }
    return NoiseReadings.latestPerSensorHour(collected, serials);
  }
}
