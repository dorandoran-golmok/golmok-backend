package com.golmok.application.port.in;

import com.golmok.domain.model.noise.NoiseDailyGrade;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface ImportNoiseCsvUseCase {

  ImportResult importFile(Path file, boolean gradePastDates);

  record ImportResult(
      String fileName,
      long totalRows,
      long matchedRows,
      long invalidRows,
      int savedRows,
      Instant firstHour,
      Instant lastHour,
      Map<String, SensorCoverage> sensors,
      List<NoiseDailyGrade> grades) {}

  record SensorCoverage(long rows, int hoursWithValue, int expectedHours) {

    public int missingHours() {
      return expectedHours - hoursWithValue;
    }
  }
}
