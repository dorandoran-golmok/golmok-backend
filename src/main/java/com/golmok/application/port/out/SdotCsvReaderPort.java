package com.golmok.application.port.out;

import com.golmok.domain.model.noise.NoiseReading;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface SdotCsvReaderPort {

  CsvReadResult read(Path file, Set<String> serials);

  record CsvReadResult(
      long totalRows,
      long matchedRows,
      long invalidRows,
      List<NoiseReading> readings,
      Map<Instant, Long> rowsPerHour) {}
}
