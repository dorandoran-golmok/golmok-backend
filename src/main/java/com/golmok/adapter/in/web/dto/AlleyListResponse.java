package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.in.GetNoiseUseCase.AlleyNoiseInfo;
import java.util.List;

public record AlleyListResponse(
    List<AlleyResponse> items, String noiseMeasurementNotice, String attribution) {

  public static AlleyListResponse from(
      List<AlleyNoiseInfo> alleys, int radiusMeters, boolean demoData) {
    return new AlleyListResponse(
        alleys.stream()
            .map(
                alley ->
                    new AlleyResponse(
                        alley.id(),
                        alley.name(),
                        alley.sensorCount(),
                        alley.sensorCount() == 0
                            ? null
                            : NoiseNotice.sensorLocation(alley.sensorCount(), radiusMeters),
                        demoData))
            .toList(),
        NoiseNotice.MEASUREMENT,
        NoiseNotice.ATTRIBUTION);
  }

  public record AlleyResponse(
      long id, String name, int sensorCount, String sensorLocationNote, boolean demoData) {}
}
