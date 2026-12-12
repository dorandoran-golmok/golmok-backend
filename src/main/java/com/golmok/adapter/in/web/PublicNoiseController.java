package com.golmok.adapter.in.web;

import com.golmok.adapter.in.web.dto.AlleyListResponse;
import com.golmok.adapter.in.web.dto.NoiseReportResponse;
import com.golmok.adapter.in.web.openapi.ApiErrors;
import com.golmok.application.port.in.GetNoiseUseCase;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "public-noise")
@RestController
@RequestMapping("/api/public/alleys")
public class PublicNoiseController {

  private final GetNoiseUseCase getNoiseUseCase;
  private final int sensorRadiusMeters;
  private final boolean demoData;

  public PublicNoiseController(
      GetNoiseUseCase getNoiseUseCase,
      @Value("${golmok.noise.sensor-radius-meters:300}") int sensorRadiusMeters,
      @Value("${golmok.demo.data:false}") boolean demoData) {
    this.getNoiseUseCase = getNoiseUseCase;
    this.sensorRadiusMeters = sensorRadiusMeters;
    this.demoData = demoData;
  }

  @GetMapping
  public AlleyListResponse alleys() {
    return AlleyListResponse.from(getNoiseUseCase.getAlleys(), sensorRadiusMeters, demoData);
  }

  @ApiErrors({ApiErrorCode.INVALID_NOISE_QUERY, ApiErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping("/{alleyId}/noise")
  public NoiseReportResponse noise(
      @PathVariable long alleyId,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
    return NoiseReportResponse.from(getNoiseUseCase.getNoise(alleyId, from, to), sensorRadiusMeters);
  }
}
