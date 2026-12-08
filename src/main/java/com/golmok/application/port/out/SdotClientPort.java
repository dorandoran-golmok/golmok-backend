package com.golmok.application.port.out;

import com.golmok.domain.model.noise.NoiseReading;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public interface SdotClientPort {

  List<NoiseReading> fetchHour(LocalDateTime sensingHour, Set<String> serials);
}
