package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.in.GetNoiseUseCase.NoiseReport;
import com.golmok.domain.model.noise.HourlyNoise;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseDailyGrade;
import com.golmok.domain.model.noise.SdotSensor;
import com.golmok.domain.model.noise.SensorHourlyNoise;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record NoiseReportResponse(
    long alleyId,
    LocalDate from,
    LocalDate to,
    String timezone,
    String unit,
    GradeWindow gradeWindow,
    String sensorLocationNote,
    List<SensorResponse> sensors,
    List<HourlyResponse> hourly,
    List<SensorHourlyResponse> sensorHourly,
    List<DailyResponse> daily,
    String measurementNotice,
    String attribution) {

  public static NoiseReportResponse from(NoiseReport report, int radiusMeters) {
    return new NoiseReportResponse(
        report.alleyId(),
        report.from(),
        report.to(),
        NoiseNotice.TIMEZONE,
        NoiseNotice.UNIT,
        new GradeWindow(report.windowStartHour(), report.windowEndHour()),
        report.sensors().isEmpty()
            ? null
            : NoiseNotice.sensorLocation(report.sensors().size(), radiusMeters),
        report.sensors().stream().map(SensorResponse::from).toList(),
        report.hourly().stream().map(HourlyResponse::from).toList(),
        report.sensorHourly().stream().map(SensorHourlyResponse::from).toList(),
        report.daily().stream().map(DailyResponse::from).toList(),
        NoiseNotice.MEASUREMENT,
        NoiseNotice.ATTRIBUTION);
  }

  public record GradeWindow(int startHour, int endHour) {}

  public record SensorResponse(
      String serial,
      String locationName,
      BigDecimal latitude,
      BigDecimal longitude,
      String notice) {

    static SensorResponse from(SdotSensor sensor) {
      return new SensorResponse(
          sensor.serial(),
          sensor.locationName(),
          sensor.latitude(),
          sensor.longitude(),
          sensor.notice());
    }
  }

  public record HourlyResponse(
      OffsetDateTime hour, BigDecimal avgNoise, BigDecimal maxNoise, int sensorCount) {

    static HourlyResponse from(HourlyNoise hourly) {
      return new HourlyResponse(
          hourly.hour().atZone(NoiseCalendar.ZONE).toOffsetDateTime(),
          hourly.avgNoise(),
          hourly.maxNoise(),
          hourly.sensorCount());
    }
  }

  public record SensorHourlyResponse(
      String serial,
      OffsetDateTime hour,
      BigDecimal avgNoise,
      BigDecimal maxNoise,
      String format) {

    static SensorHourlyResponse from(SensorHourlyNoise hourly) {
      return new SensorHourlyResponse(
          hourly.serial(),
          hourly.hour().atZone(NoiseCalendar.ZONE).toOffsetDateTime(),
          hourly.avgNoise(),
          hourly.maxNoise(),
          hourly.format().name());
    }
  }

  public record DailyResponse(
      LocalDate date,
      Integer grade,
      String quality,
      BigDecimal windowAvg,
      BigDecimal windowMax,
      int sensorCount,
      int hourCount,
      BigDecimal dashShare) {

    static DailyResponse from(NoiseDailyGrade grade) {
      return new DailyResponse(
          grade.gradeDate(),
          grade.grade(),
          grade.quality().name(),
          grade.windowAvg(),
          grade.windowMax(),
          grade.sensorCount(),
          grade.hourCount(),
          grade.dashShare());
    }
  }
}
