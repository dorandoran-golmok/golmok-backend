package com.golmok.application.port.in;

import com.golmok.domain.model.noise.HourlyNoise;
import com.golmok.domain.model.noise.NoiseDailyGrade;
import com.golmok.domain.model.noise.SdotSensor;
import com.golmok.domain.model.noise.SensorHourlyNoise;
import java.time.LocalDate;
import java.util.List;

public interface GetNoiseUseCase {

  int MAX_RANGE_DAYS = 31;

  NoiseReport getNoise(long alleyId, LocalDate from, LocalDate to);

  List<AlleyNoiseInfo> getAlleys();

  record NoiseReport(
      long alleyId,
      LocalDate from,
      LocalDate to,
      List<SdotSensor> sensors,
      List<HourlyNoise> hourly,
      List<SensorHourlyNoise> sensorHourly,
      List<NoiseDailyGrade> daily,
      int windowStartHour,
      int windowEndHour) {}

  record AlleyNoiseInfo(long id, String name, int sensorCount) {}
}
