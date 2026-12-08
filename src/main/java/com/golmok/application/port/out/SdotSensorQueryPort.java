package com.golmok.application.port.out;

import com.golmok.domain.model.noise.SdotSensor;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface SdotSensorQueryPort {

  Set<String> registeredSerials();

  List<SdotSensor> sensorsOfAlley(long alleyId);

  Map<Long, List<SdotSensor>> sensorsByAlley();
}
