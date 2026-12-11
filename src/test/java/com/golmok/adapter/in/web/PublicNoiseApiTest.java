package com.golmok.adapter.in.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.golmok.application.port.in.GradeNoiseUseCase;
import com.golmok.application.port.out.NoiseReadingRepositoryPort;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import com.golmok.domain.model.noise.SensingFormat;
import com.golmok.support.NoiseTestData;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PublicNoiseApiTest extends ApiTestSupport {

  private static final LocalDate DATE = LocalDate.parse("2026-11-23");
  private static final String A = "APITESTA0001";
  private static final String B = "APITESTB0001";
  private static final String FLAT = "V02Q1940390";

  @Autowired NoiseReadingRepositoryPort noiseReadingRepositoryPort;
  @Autowired GradeNoiseUseCase gradeNoiseUseCase;

  @BeforeEach
  void setUpNoise() {
    NoiseTestData.reset(ownerJdbc());
    NoiseTestData.useOnlySensors(ownerJdbc(), 1L, A, B);
  }

  private static NoiseReading reading(String serial, int hour, String avg, String max) {
    return new NoiseReading(
        serial,
        NoiseCalendar.startOfHour(DATE, hour),
        null,
        max == null ? null : new BigDecimal(max),
        avg == null ? null : new BigDecimal(avg),
        1,
        NoiseSource.CSV,
        null);
  }

  private static NoiseReading dash(String serial, int hour, String avg, String max) {
    Instant measured = NoiseCalendar.startOfHour(DATE, hour);
    return new NoiseReading(
        serial,
        measured,
        null,
        new BigDecimal(max),
        new BigDecimal(avg),
        1,
        NoiseSource.API,
        measured.plusSeconds(12 * 3600),
        SensingFormat.DASH,
        measured);
  }

  @Test
  @DisplayName("시간별 값은 센서 간 에너지 평균이고 일별 등급과 출처 표기가 함께 나온다")
  void noiseReport() throws Exception {
    noiseReadingRepositoryPort.upsertAll(
        List.of(
            reading(A, 21, "50", "60"),
            reading(B, 21, "60", "70"),
            reading(A, 22, "54", "58"),
            reading(B, 22, null, null)));
    gradeNoiseUseCase.gradeDay(DATE);

    mockMvc
        .perform(get("/api/public/alleys/1/noise").param("from", "2026-11-23").param("to", "2026-11-23"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.timezone").value("Asia/Seoul"))
        .andExpect(jsonPath("$.unit").value("dB"))
        .andExpect(jsonPath("$.gradeWindow.startHour").value(18))
        .andExpect(jsonPath("$.gradeWindow.endHour").value(24))
        .andExpect(jsonPath("$.sensors.length()").value(2))
        .andExpect(jsonPath("$.sensorLocationNote").value("센서 위치: 역 기준 반경 300m 안 2대"))
        .andExpect(jsonPath("$.hourly.length()").value(2))
        .andExpect(jsonPath("$.hourly[0].hour").value("2026-11-23T21:00:00+09:00"))
        .andExpect(jsonPath("$.hourly[0].avgNoise").value(57.4))
        .andExpect(jsonPath("$.hourly[0].maxNoise").value(70.0))
        .andExpect(jsonPath("$.hourly[0].sensorCount").value(2))
        .andExpect(jsonPath("$.hourly[1].sensorCount").value(1))
        .andExpect(jsonPath("$.sensorHourly.length()").value(3))
        .andExpect(jsonPath("$.sensorHourly[0].serial").value(A))
        .andExpect(jsonPath("$.sensorHourly[0].hour").value("2026-11-23T21:00:00+09:00"))
        .andExpect(jsonPath("$.sensorHourly[0].avgNoise").value(50.0))
        .andExpect(jsonPath("$.sensorHourly[0].maxNoise").value(60.0))
        .andExpect(jsonPath("$.sensorHourly[1].serial").value(B))
        .andExpect(jsonPath("$.sensorHourly[1].avgNoise").value(60.0))
        .andExpect(jsonPath("$.sensorHourly[2].serial").value(A))
        .andExpect(jsonPath("$.sensorHourly[2].hour").value("2026-11-23T22:00:00+09:00"))
        .andExpect(jsonPath("$.sensorHourly[0].format").value("COLON"))
        .andExpect(jsonPath("$.sensors[0].notice").doesNotExist())
        .andExpect(jsonPath("$.daily[0].dashShare").value(0.0))
        .andExpect(jsonPath("$.daily[0].date").value("2026-11-23"))
        .andExpect(jsonPath("$.daily[0].grade").value(3))
        .andExpect(jsonPath("$.daily[0].quality").value("C"))
        .andExpect(jsonPath("$.daily[0].windowAvg").value(56.03))
        .andExpect(jsonPath("$.measurementNotice").value("S-DoT 간이측정기 기준, 법정 측정값 아님"))
        .andExpect(jsonPath("$.attribution").value("서울특별시 S-DoT 환경정보, 서울 열린데이터광장"));
  }

  @Test
  @DisplayName("센서별 시간값에 행 형식이, 일별 등급에 대시 칸 비율이, 센서 정보에 상태 안내가 나온다")
  void formatDashShareAndNotice() throws Exception {
    NoiseTestData.useOnlySensors(ownerJdbc(), 1L, A, FLAT);
    noiseReadingRepositoryPort.upsertAll(
        List.of(
            reading(FLAT, 20, "46", "50"),
            dash(A, 20, "60", "70"),
            reading(FLAT, 21, "47", "51"),
            reading(A, 21, "58", "66")));
    gradeNoiseUseCase.gradeDay(DATE);

    mockMvc
        .perform(get("/api/public/alleys/1/noise").param("from", "2026-11-23").param("to", "2026-11-23"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sensors[0].serial").value(A))
        .andExpect(jsonPath("$.sensors[0].notice").doesNotExist())
        .andExpect(jsonPath("$.sensors[1].serial").value(FLAT))
        .andExpect(
            jsonPath("$.sensors[1].notice")
                .value("2026-12-03 데이터 형식 변경 이후 저녁 값이 46~47 dB로 거의 일정함. 센서 상태 확인 중."))
        .andExpect(jsonPath("$.sensorHourly[0].serial").value(A))
        .andExpect(jsonPath("$.sensorHourly[0].format").value("DASH"))
        .andExpect(jsonPath("$.sensorHourly[1].format").value("COLON"))
        .andExpect(jsonPath("$.sensorHourly[2].format").value("COLON"))
        .andExpect(jsonPath("$.daily[0].dashShare").value(0.25));
    org.assertj.core.api.Assertions.assertThat(
            ownerJdbc()
                .queryForObject(
                    "SELECT dash_cells FROM noise_daily_grade WHERE alley_id = 1 AND grade_date = ?",
                    Integer.class,
                    DATE))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("기간은 최대 31일, 시작일이 종료일보다 늦으면 400, 없는 골목은 404")
  void rangeRules() throws Exception {
    mockMvc
        .perform(get("/api/public/alleys/1/noise").param("from", "2026-11-01").param("to", "2026-12-01"))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/public/alleys/1/noise").param("from", "2026-11-01").param("to", "2026-12-02"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_NOISE_QUERY"));
    mockMvc
        .perform(get("/api/public/alleys/1/noise").param("from", "2026-11-02").param("to", "2026-11-01"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/public/alleys/99/noise"))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/public/alleys/1/noise"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.to").value(todayKst().toString()))
        .andExpect(jsonPath("$.from").value(todayKst().minusDays(6).toString()));
  }

  @Test
  @DisplayName("골목 목록은 센서 수와 측정값 성격, 출처를 알린다")
  void alleys() throws Exception {
    mockMvc
        .perform(get("/api/public/alleys"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(2))
        .andExpect(jsonPath("$.items[0].id").value(1))
        .andExpect(jsonPath("$.items[0].name").value("창동역상점가"))
        .andExpect(jsonPath("$.items[0].sensorCount").value(2))
        .andExpect(jsonPath("$.items[1].sensorCount").value(0))
        .andExpect(jsonPath("$.items[1].sensorLocationNote").doesNotExist())
        .andExpect(jsonPath("$.noiseMeasurementNotice").value("S-DoT 간이측정기 기준, 법정 측정값 아님"))
        .andExpect(jsonPath("$.attribution").value("서울특별시 S-DoT 환경정보, 서울 열린데이터광장"));
  }
}
