package com.golmok.application.port.in;

import com.golmok.domain.model.noise.NoiseDailyGrade;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface ImportNoiseCsvUseCase {

  ImportReport importFiles(List<Path> files, GradeOptions options);

  record GradeOptions(boolean grade, LocalDate from, LocalDate to) {

    public GradeOptions {
      if ((from == null) != (to == null)) {
        throw new IllegalArgumentException("grade-from과 grade-to는 함께 지정해야 합니다.");
      }
      if (from != null && from.isAfter(to)) {
        throw new IllegalArgumentException("grade-from이 grade-to보다 늦습니다.");
      }
    }

    public boolean hasRange() {
      return from != null;
    }
  }

  record FileStats(
      String fileName,
      long totalRows,
      long matchedRows,
      long invalidRows,
      Instant firstFullHour,
      Instant lastFullHour) {}

  record SensorCoverage(long rows, int hoursWithValue, int expectedHours) {

    public int missingHours() {
      return expectedHours - hoursWithValue;
    }
  }

  record AlleyEveningStats(
      int evaluatedDays,
      int daysWithoutData,
      BigDecimal min,
      BigDecimal p25,
      BigDecimal median,
      BigDecimal p75,
      BigDecimal max,
      Map<Integer, Integer> gradeDays,
      Map<String, Integer> qualityDays) {}

  record ImportReport(
      List<FileStats> files,
      long selectedRows,
      int savedRows,
      Map<String, Long> droppedRows,
      Map<String, SensorCoverage> sensors,
      List<NoiseDailyGrade> newGrades,
      List<LocalDate> gradedDates,
      Map<LocalDate, String> skippedDates,
      Map<Long, AlleyEveningStats> alleys) {}
}
