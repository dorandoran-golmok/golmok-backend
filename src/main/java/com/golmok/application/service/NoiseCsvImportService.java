package com.golmok.application.service;

import com.golmok.application.port.in.GradeNoiseUseCase;
import com.golmok.application.port.in.ImportNoiseCsvUseCase;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.application.port.out.SdotCsvReaderPort;
import com.golmok.application.port.out.SdotCsvReaderPort.CsvReadStats;
import com.golmok.application.port.out.SdotSensorQueryPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseDailyGrade;
import com.golmok.domain.model.noise.NoiseGradePolicy;
import com.golmok.domain.model.noise.NoiseReading;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NoiseCsvImportService implements ImportNoiseCsvUseCase {

  private static final int BATCH_SIZE = 500;

  private final SdotCsvReaderPort sdotCsvReaderPort;
  private final SdotSensorQueryPort sdotSensorQueryPort;
  private final NoiseReadingRepositoryPort noiseReadingRepositoryPort;
  private final GradeNoiseUseCase gradeNoiseUseCase;
  private final NoiseGradePolicy noiseGradePolicy;
  private final Clock clock;

  @Override
  public ImportResult importFile(Path file, boolean gradePastDates) {
    Set<String> serials = sdotSensorQueryPort.registeredSerials();
    Map<String, long[]> rowsBySensor = new TreeMap<>();
    Map<String, Set<Instant>> hoursBySensor = new TreeMap<>();
    serials.forEach(
        serial -> {
          rowsBySensor.put(serial, new long[1]);
          hoursBySensor.put(serial, new HashSet<>());
        });
    Instant[] span = new Instant[2];
    AtomicInteger saved = new AtomicInteger();
    CsvReadStats stats =
        sdotCsvReaderPort.read(
            file,
            serials,
            BATCH_SIZE,
            batch -> {
              saved.addAndGet(noiseReadingRepositoryPort.upsertAll(batch));
              for (NoiseReading reading : batch) {
                rowsBySensor.get(reading.sensorSerial())[0]++;
                if (reading.hasAverage()) {
                  hoursBySensor.get(reading.sensorSerial()).add(reading.measuredHour());
                }
                Instant hour = reading.measuredHour();
                span[0] = span[0] == null || hour.isBefore(span[0]) ? hour : span[0];
                span[1] = span[1] == null || hour.isAfter(span[1]) ? hour : span[1];
              }
            });
    int expected =
        span[0] == null ? 0 : (int) Duration.between(span[0], span[1]).toHours() + 1;
    Map<String, SensorCoverage> coverage = new TreeMap<>();
    rowsBySensor.forEach(
        (serial, rows) ->
            coverage.put(
                serial, new SensorCoverage(rows[0], hoursBySensor.get(serial).size(), expected)));
    List<NoiseDailyGrade> grades = new ArrayList<>();
    if (gradePastDates && span[0] != null) {
      for (LocalDate date : coveredPastDates(span[0], span[1])) {
        grades.addAll(gradeNoiseUseCase.gradeDay(date));
      }
    }
    return new ImportResult(
        file.getFileName().toString(),
        stats.totalRows(),
        stats.matchedRows(),
        stats.invalidRows(),
        saved.get(),
        span[0],
        span[1],
        coverage,
        grades);
  }

  private List<LocalDate> coveredPastDates(Instant firstHour, Instant lastHour) {
    LocalDate today = LocalDate.now(clock.withZone(NoiseCalendar.ZONE));
    Instant coveredUntil = lastHour.plus(Duration.ofHours(1));
    List<LocalDate> dates = new ArrayList<>();
    for (LocalDate date = LocalDate.ofInstant(firstHour, NoiseCalendar.ZONE);
        !date.isAfter(LocalDate.ofInstant(lastHour, NoiseCalendar.ZONE));
        date = date.plusDays(1)) {
      boolean windowInFile =
          !noiseGradePolicy.windowStart(date).isBefore(firstHour)
              && !noiseGradePolicy.windowEnd(date).isAfter(coveredUntil);
      if (date.isBefore(today) && windowInFile) {
        dates.add(date);
      }
    }
    return dates;
  }
}
