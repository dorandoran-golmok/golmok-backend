package com.golmok.application.service;

import com.golmok.application.port.in.GradeNoiseUseCase;
import com.golmok.application.port.out.NoiseGradeRepositoryPort;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.application.port.out.SdotSensorQueryPort;
import com.golmok.domain.model.noise.NoiseDailyGrade;
import com.golmok.domain.model.noise.NoiseGradePolicy;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.SdotSensor;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NoiseGradeService implements GradeNoiseUseCase {

  private final SdotSensorQueryPort sdotSensorQueryPort;
  private final NoiseReadingRepositoryPort noiseReadingRepositoryPort;
  private final NoiseGradeRepositoryPort noiseGradeRepositoryPort;
  private final NoiseGradePolicy noiseGradePolicy;
  private final Clock clock;

  @Override
  @Transactional
  public List<NoiseDailyGrade> gradeDay(LocalDate date) {
    List<NoiseDailyGrade> results = new ArrayList<>();
    for (Map.Entry<Long, List<SdotSensor>> alley : sdotSensorQueryPort.sensorsByAlley().entrySet()) {
      long alleyId = alley.getKey();
      Optional<NoiseDailyGrade> existing = noiseGradeRepositoryPort.find(alleyId, date);
      if (existing.isPresent()) {
        results.add(existing.get());
        continue;
      }
      Set<String> serials = new LinkedHashSet<>();
      alley.getValue().forEach(sensor -> serials.add(sensor.serial()));
      List<NoiseReading> readings =
          noiseReadingRepositoryPort.findBySensors(
              serials, noiseGradePolicy.windowStart(date), noiseGradePolicy.windowEnd(date));
      Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
      NoiseDailyGrade grade = noiseGradePolicy.evaluate(alleyId, date, serials, readings, now);
      noiseGradeRepositoryPort.insertIfAbsent(grade);
      NoiseDailyGrade stored = noiseGradeRepositoryPort.find(alleyId, date).orElse(grade);
      log.info(
          "소음 등급 확정 alley={} date={} grade={} quality={} cells={}/{} dash={}",
          alleyId,
          date,
          stored.grade(),
          stored.quality(),
          stored.filledCells(),
          stored.expectedCells(),
          stored.dashCells());
      results.add(stored);
    }
    return results;
  }
}
