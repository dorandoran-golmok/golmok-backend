package com.golmok.application.service;

import com.golmok.application.port.in.GetNoiseUseCase;
import com.golmok.application.port.out.AlleyQueryPort;
import com.golmok.application.port.out.NoiseGradeRepositoryPort;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.application.port.out.SdotSensorQueryPort;
import com.golmok.domain.exception.InvalidNoiseQueryException;
import com.golmok.domain.model.noise.HourlyNoise;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseGradePolicy;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.SdotSensor;
import com.golmok.domain.model.noise.SensorHourlyNoise;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoiseQueryService implements GetNoiseUseCase {

  private static final int DEFAULT_RANGE_DAYS = 7;

  private final AlleyGuard alleyGuard;
  private final AlleyQueryPort alleyQueryPort;
  private final SdotSensorQueryPort sdotSensorQueryPort;
  private final NoiseReadingRepositoryPort noiseReadingRepositoryPort;
  private final NoiseGradeRepositoryPort noiseGradeRepositoryPort;
  private final NoiseGradePolicy noiseGradePolicy;
  private final Clock clock;

  @Override
  public NoiseReport getNoise(long alleyId, LocalDate from, LocalDate to) {
    alleyGuard.requireExists(alleyId);
    LocalDate end = to != null ? to : (from != null ? from.plusDays(DEFAULT_RANGE_DAYS - 1) : today());
    LocalDate start = from != null ? from : end.minusDays(DEFAULT_RANGE_DAYS - 1);
    if (start.isAfter(end)) {
      throw new InvalidNoiseQueryException("조회 시작일이 종료일보다 늦습니다.");
    }
    if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_RANGE_DAYS) {
      throw new InvalidNoiseQueryException("조회 기간은 최대 " + MAX_RANGE_DAYS + "일입니다.");
    }
    List<SdotSensor> sensors = sdotSensorQueryPort.sensorsOfAlley(alleyId);
    Set<String> serials = new LinkedHashSet<>();
    sensors.forEach(sensor -> serials.add(sensor.serial()));
    List<NoiseReading> readings =
        noiseReadingRepositoryPort.findBySensors(
            serials,
            NoiseCalendar.startOfHour(start, 0),
            NoiseCalendar.startOfHour(end.plusDays(1), 0));
    List<HourlyNoise> hourly = HourlyNoise.aggregate(readings, serials);
    return new NoiseReport(
        alleyId,
        start,
        end,
        sensors,
        hourly,
        SensorHourlyNoise.of(readings, serials),
        noiseGradeRepositoryPort.findByAlley(alleyId, start, end),
        noiseGradePolicy.windowStartHour(),
        noiseGradePolicy.windowEndHour());
  }

  @Override
  public List<AlleyNoiseInfo> getAlleys() {
    Map<Long, List<SdotSensor>> sensors = sdotSensorQueryPort.sensorsByAlley();
    return alleyQueryPort.findAll().stream()
        .map(
            alley ->
                new AlleyNoiseInfo(
                    alley.id(), alley.name(), sensors.getOrDefault(alley.id(), List.of()).size()))
        .toList();
  }

  private LocalDate today() {
    return LocalDate.now(clock.withZone(NoiseCalendar.ZONE));
  }
}
