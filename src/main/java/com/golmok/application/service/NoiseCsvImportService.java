package com.golmok.application.service;

import com.golmok.application.port.in.GradeNoiseUseCase;
import com.golmok.application.port.in.ImportNoiseCsvUseCase;
import com.golmok.application.port.out.NoiseGradeRepositoryPort;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.application.port.out.SdotCsvReaderPort;
import com.golmok.application.port.out.SdotCsvReaderPort.CsvReadResult;
import com.golmok.application.port.out.SdotSensorQueryPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseDailyGrade;
import com.golmok.domain.model.noise.NoiseGradePolicy;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseReadingSelection;
import com.golmok.domain.model.noise.NoiseReadingSelection.Result;
import com.golmok.domain.model.noise.SdotSensor;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class NoiseCsvImportService implements ImportNoiseCsvUseCase {

  static final String PARTIAL_WINDOW = "partial_window";
  static final String NOT_SETTLED = "not_settled";
  static final String ALREADY_DECIDED = "already_decided";
  static final String GRADING_OFF = "grading_off";

  private final SdotCsvReaderPort sdotCsvReaderPort;
  private final SdotSensorQueryPort sdotSensorQueryPort;
  private final NoiseReadingRepositoryPort noiseReadingRepositoryPort;
  private final NoiseGradeRepositoryPort noiseGradeRepositoryPort;
  private final GradeNoiseUseCase gradeNoiseUseCase;
  private final NoiseGradePolicy noiseGradePolicy;
  private final NoiseReadingSelection selection;
  private final Clock clock;
  private final int gradeDelayDays;

  public NoiseCsvImportService(
      SdotCsvReaderPort sdotCsvReaderPort,
      SdotSensorQueryPort sdotSensorQueryPort,
      NoiseReadingRepositoryPort noiseReadingRepositoryPort,
      NoiseGradeRepositoryPort noiseGradeRepositoryPort,
      GradeNoiseUseCase gradeNoiseUseCase,
      NoiseGradePolicy noiseGradePolicy,
      NoiseReadingSelection selection,
      Clock clock,
      @Value("${golmok.noise.grade-delay-days:1}") int gradeDelayDays) {
    this.sdotCsvReaderPort = sdotCsvReaderPort;
    this.sdotSensorQueryPort = sdotSensorQueryPort;
    this.noiseReadingRepositoryPort = noiseReadingRepositoryPort;
    this.noiseGradeRepositoryPort = noiseGradeRepositoryPort;
    this.gradeNoiseUseCase = gradeNoiseUseCase;
    this.noiseGradePolicy = noiseGradePolicy;
    this.selection = selection;
    this.clock = clock;
    this.gradeDelayDays = gradeDelayDays;
  }

  @Override
  public ImportReport importFiles(List<Path> files, GradeOptions options) {
    Set<String> serials = sdotSensorQueryPort.registeredSerials();
    List<FileStats> fileStats = new ArrayList<>();
    List<NoiseReading> raw = new ArrayList<>();
    Map<Instant, Long> rowsPerHour = new HashMap<>();
    for (Path file : files) {
      CsvReadResult result = sdotCsvReaderPort.read(file, serials);
      raw.addAll(result.readings());
      result.rowsPerHour().forEach((hour, count) -> rowsPerHour.merge(hour, count, Long::sum));
      TreeSet<Instant> fileHours = fullHours(result.rowsPerHour());
      fileStats.add(
          new FileStats(
              file.getFileName().toString(),
              result.totalRows(),
              result.matchedRows(),
              result.invalidRows(),
              fileHours.isEmpty() ? null : fileHours.first(),
              fileHours.isEmpty() ? null : fileHours.last()));
    }
    Result selected = selection.select(raw, serials);
    int saved = noiseReadingRepositoryPort.upsertAll(selected.kept());
    Map<String, Long> dropped = new TreeMap<>();
    selected.dropped().forEach((reason, count) -> dropped.put(reason.code(), count));

    TreeSet<Instant> covered = fullHours(rowsPerHour);
    Map<String, SensorCoverage> sensors = coverage(serials, selected.kept(), covered);

    List<LocalDate> candidates = candidateDates(new TreeSet<>(rowsPerHour.keySet()), options);
    LocalDate lastSettled = LocalDate.now(clock.withZone(NoiseCalendar.ZONE)).minusDays(gradeDelayDays);
    Map<LocalDate, String> skipped = new TreeMap<>();
    List<LocalDate> evaluable = new ArrayList<>();
    List<LocalDate> graded = new ArrayList<>();
    List<NoiseDailyGrade> newGrades = new ArrayList<>();
    Map<Long, List<SdotSensor>> alleys = sdotSensorQueryPort.sensorsByAlley();
    for (LocalDate date : candidates) {
      if (!options.hasRange() && !windowCovered(date, covered)) {
        skipped.put(date, PARTIAL_WINDOW);
        continue;
      }
      evaluable.add(date);
      if (date.isAfter(lastSettled)) {
        skipped.put(date, NOT_SETTLED);
        continue;
      }
      if (!options.grade()) {
        skipped.put(date, GRADING_OFF);
        continue;
      }
      Set<Long> undecided = new HashSet<>();
      alleys.keySet().stream()
          .filter(alleyId -> noiseGradeRepositoryPort.find(alleyId, date).isEmpty())
          .forEach(undecided::add);
      if (undecided.isEmpty()) {
        skipped.put(date, ALREADY_DECIDED);
        continue;
      }
      gradeNoiseUseCase.gradeDay(date).stream()
          .filter(grade -> undecided.contains(grade.alleyId()))
          .forEach(newGrades::add);
      graded.add(date);
    }
    return new ImportReport(
        fileStats,
        selected.kept().size(),
        saved,
        dropped,
        sensors,
        newGrades,
        graded,
        skipped,
        eveningStats(alleys, evaluable));
  }

  static TreeSet<Instant> fullHours(Map<Instant, Long> rowsPerHour) {
    TreeSet<Instant> hours = new TreeSet<>();
    if (rowsPerHour.isEmpty()) {
      return hours;
    }
    List<Long> counts = new ArrayList<>(rowsPerHour.values());
    counts.sort(Long::compare);
    long median = counts.get(counts.size() / 2);
    rowsPerHour.forEach(
        (hour, count) -> {
          if (count * 2 >= median) {
            hours.add(hour);
          }
        });
    return hours;
  }

  private List<LocalDate> candidateDates(TreeSet<Instant> hours, GradeOptions options) {
    List<LocalDate> dates = new ArrayList<>();
    LocalDate first;
    LocalDate last;
    if (options.hasRange()) {
      first = options.from();
      last = options.to();
    } else if (hours.isEmpty()) {
      return dates;
    } else {
      first = LocalDate.ofInstant(hours.first(), NoiseCalendar.ZONE);
      last = LocalDate.ofInstant(hours.last(), NoiseCalendar.ZONE);
    }
    for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
      dates.add(date);
    }
    return dates;
  }

  private boolean windowCovered(LocalDate date, Set<Instant> covered) {
    for (Instant hour = noiseGradePolicy.windowStart(date);
        hour.isBefore(noiseGradePolicy.windowEnd(date));
        hour = hour.plusSeconds(3600)) {
      if (!covered.contains(hour)) {
        return false;
      }
    }
    return true;
  }

  private static Map<String, SensorCoverage> coverage(
      Set<String> serials, List<NoiseReading> kept, Set<Instant> covered) {
    Map<String, long[]> rows = new TreeMap<>();
    Map<String, Set<Instant>> hours = new HashMap<>();
    serials.forEach(
        serial -> {
          rows.put(serial, new long[1]);
          hours.put(serial, new HashSet<>());
        });
    for (NoiseReading reading : kept) {
      rows.get(reading.sensorSerial())[0]++;
      if (reading.hasAverage() && covered.contains(reading.measuredHour())) {
        hours.get(reading.sensorSerial()).add(reading.measuredHour());
      }
    }
    Map<String, SensorCoverage> result = new LinkedHashMap<>();
    rows.forEach(
        (serial, count) ->
            result.put(
                serial, new SensorCoverage(count[0], hours.get(serial).size(), covered.size())));
    return result;
  }

  private Map<Long, AlleyEveningStats> eveningStats(
      Map<Long, List<SdotSensor>> alleys, List<LocalDate> dates) {
    Map<Long, AlleyEveningStats> result = new TreeMap<>();
    Instant now = clock.instant();
    alleys.forEach(
        (alleyId, sensors) -> {
          Set<String> serials = new LinkedHashSet<>();
          sensors.forEach(sensor -> serials.add(sensor.serial()));
          List<BigDecimal> averages = new ArrayList<>();
          Map<Integer, Integer> gradeDays = new TreeMap<>();
          Map<String, Integer> qualityDays = new TreeMap<>();
          int noData = 0;
          for (LocalDate date : dates) {
            List<NoiseReading> readings =
                noiseReadingRepositoryPort.findBySensors(
                    serials, noiseGradePolicy.windowStart(date), noiseGradePolicy.windowEnd(date));
            NoiseDailyGrade grade = noiseGradePolicy.evaluate(alleyId, date, serials, readings, now);
            qualityDays.merge(grade.quality().name(), 1, Integer::sum);
            if (grade.grade() == null) {
              noData++;
              continue;
            }
            averages.add(grade.windowAvg());
            gradeDays.merge(grade.grade(), 1, Integer::sum);
          }
          averages.sort(BigDecimal::compareTo);
          result.put(
              alleyId,
              new AlleyEveningStats(
                  dates.size(),
                  noData,
                  percentile(averages, 0),
                  percentile(averages, 25),
                  percentile(averages, 50),
                  percentile(averages, 75),
                  percentile(averages, 100),
                  gradeDays,
                  qualityDays));
        });
    return result;
  }

  static BigDecimal percentile(List<BigDecimal> sorted, int percent) {
    if (sorted.isEmpty()) {
      return null;
    }
    BigDecimal position =
        BigDecimal.valueOf(sorted.size() - 1L)
            .multiply(BigDecimal.valueOf(percent))
            .divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
    int lower = position.intValue();
    int upper = Math.min(lower + 1, sorted.size() - 1);
    BigDecimal fraction = position.subtract(BigDecimal.valueOf(lower));
    BigDecimal value =
        sorted.get(lower).add(sorted.get(upper).subtract(sorted.get(lower)).multiply(fraction));
    return value.setScale(2, RoundingMode.HALF_UP);
  }
}
