package com.golmok.application.port.out;

import com.golmok.domain.model.noise.NoiseReading;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public interface SdotCsvReaderPort {

  CsvReadStats read(Path file, Set<String> serials, int batchSize, Consumer<List<NoiseReading>> sink);

  record CsvReadStats(long totalRows, long matchedRows, long invalidRows) {}
}
