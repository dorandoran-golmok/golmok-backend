package com.golmok.application.port.out;

import com.golmok.domain.model.noise.NoiseReading;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface NoiseReadingRepositoryPort {

  int upsertAll(Collection<NoiseReading> readings);

  List<NoiseReading> findBySensors(Collection<String> serials, Instant from, Instant toExclusive);
}
