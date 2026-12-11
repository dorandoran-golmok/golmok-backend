package com.golmok.domain.model.noise;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NoiseGradePolicyTest {

  private static final LocalDate DATE = LocalDate.parse("2026-11-23");
  private static final Instant DECIDED = Instant.parse("2026-11-23T15:30:00Z");
  private static final Set<String> SENSORS = Set.of("SENSORA0001", "SENSORB0001");

  private final NoiseGradePolicy policy =
      new NoiseGradePolicy(
          18,
          24,
          List.of(new BigDecimal("50"), new BigDecimal("55"), new BigDecimal("60"), new BigDecimal("65")),
          new BigDecimal("0.90"),
          new BigDecimal("0.60"));

  private static NoiseReading at(String serial, int hour, String avg, String max, int dataNo) {
    return new NoiseReading(
        serial,
        NoiseCalendar.startOfHour(DATE, hour),
        null,
        max == null ? null : new BigDecimal(max),
        avg == null ? null : new BigDecimal(avg),
        dataNo,
        NoiseSource.CSV,
        null);
  }

  private static List<NoiseReading> fullWindow(String avgA, String avgB) {
    List<NoiseReading> readings = new ArrayList<>();
    for (int hour = 18; hour < 24; hour++) {
      readings.add(at("SENSORA0001", hour, avgA, avgA, 1));
      readings.add(at("SENSORB0001", hour, avgB, avgB, 1));
    }
    return readings;
  }

  @ParameterizedTest(name = "평균 {0} dB → {1}등급")
  @CsvSource({"0,1", "49.99,1", "50,2", "54.99,2", "55,3", "59.99,3", "60,4", "64.99,4", "65,5", "130,5"})
  @DisplayName("경계값과 같으면 위 등급이다")
  void gradeBoundaries(String average, int grade) {
    assertThat(policy.gradeOf(new BigDecimal(average))).isEqualTo(grade);
  }

  @ParameterizedTest(name = "{0}/{1} 칸 → {2}")
  @CsvSource({"12,12,A", "11,12,A", "9,10,A", "8,10,B", "6,10,B", "5,10,C", "1,12,C", "0,12,C", "0,0,C"})
  @DisplayName("품질은 값이 있는 칸 비율로 A ≥ 90%, B ≥ 60%, 나머지 C")
  void qualityBoundaries(int filled, int expected, NoiseQuality quality) {
    assertThat(policy.qualityOf(filled, expected)).isEqualTo(quality);
  }

  @Test
  @DisplayName("시간별 센서 에너지 평균을 낸 뒤 그 에너지 평균을 등급에 쓴다")
  void averageOfHourlyAverages() {
    NoiseDailyGrade grade = policy.evaluate(1L, DATE, SENSORS, fullWindow("54", "56"), DECIDED);

    assertThat(grade.windowAvg()).isEqualByComparingTo("55.11");
    assertThat(grade.grade()).isEqualTo(3);
    assertThat(grade.windowMax()).isEqualByComparingTo("56");
    assertThat(grade.quality()).isEqualTo(NoiseQuality.A);
    assertThat(grade.filledCells()).isEqualTo(12);
    assertThat(grade.expectedCells()).isEqualTo(12);
    assertThat(grade.sensorCount()).isEqualTo(2);
    assertThat(grade.hourCount()).isEqualTo(6);
    assertThat(grade.criteria()).isEqualTo("window=18-24;grades=50,55,60,65;quality=0.90,0.60;avg=energy");
  }

  @Test
  @DisplayName("한 센서만 있는 시간과 두 센서가 있는 시간은 시간 단위로 먼저 평균한다")
  void hoursWeighEqually() {
    List<NoiseReading> readings =
        List.of(
            at("SENSORA0001", 18, "50", null, 1),
            at("SENSORB0001", 18, "60", null, 1),
            at("SENSORA0001", 19, "70", null, 1));

    NoiseDailyGrade grade = policy.evaluate(1L, DATE, SENSORS, readings, DECIDED);

    assertThat(grade.windowAvg()).isEqualByComparingTo("67.22");
    assertThat(grade.grade()).isEqualTo(5);
    assertThat(grade.windowMax()).isEqualByComparingTo("70");
    assertThat(grade.quality()).isEqualTo(NoiseQuality.C);
    assertThat(grade.hourCount()).isEqualTo(2);
  }

  @Test
  @DisplayName("기준 시간대 밖, 등록되지 않은 센서, 값이 빈 칸은 세지 않고 DATA_NO 2를 우선한다")
  void filtersAndPrecedence() {
    List<NoiseReading> readings = new ArrayList<>(fullWindow("50", "50"));
    readings.add(at("SENSORA0001", 17, "99", "99", 2));
    readings.add(NoiseReadingTest.reading(
        "SENSORA0001", NoiseCalendar.startOfHour(DATE, 24), "99", 2, null));
    readings.add(at("OTHERSENSOR1", 20, "99", "99", 2));
    readings.add(at("SENSORA0001", 20, "62", "62", 2));
    readings.set(1, at("SENSORB0001", 18, null, null, 1));

    NoiseDailyGrade grade = policy.evaluate(1L, DATE, SENSORS, readings, DECIDED);

    assertThat(grade.filledCells()).isEqualTo(11);
    assertThat(grade.quality()).isEqualTo(NoiseQuality.A);
    assertThat(grade.windowMax()).isEqualByComparingTo("62");
    assertThat(grade.windowAvg()).isEqualByComparingTo("53.50");
  }

  @Test
  @DisplayName("데이터가 하나도 없으면 등급 없이 품질 C")
  void noData() {
    NoiseDailyGrade grade = policy.evaluate(1L, DATE, SENSORS, List.of(), DECIDED);

    assertThat(grade.grade()).isNull();
    assertThat(grade.graded()).isFalse();
    assertThat(grade.quality()).isEqualTo(NoiseQuality.C);
    assertThat(grade.windowAvg()).isNull();
    assertThat(grade.expectedCells()).isEqualTo(12);
  }

  @Test
  @DisplayName("설정이 잘못되면 만들 수 없다")
  void invalidConfiguration() {
    List<BigDecimal> four =
        List.of(BigDecimal.ONE, BigDecimal.valueOf(2), BigDecimal.valueOf(3), BigDecimal.TEN);
    BigDecimal a = new BigDecimal("0.9");
    BigDecimal b = new BigDecimal("0.6");
    assertThatThrownBy(() -> new NoiseGradePolicy(18, 25, four, a, b))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new NoiseGradePolicy(20, 18, four, a, b))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new NoiseGradePolicy(18, 24, four.subList(0, 3), a, b))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new NoiseGradePolicy(18, 24, List.of(BigDecimal.TEN, BigDecimal.valueOf(2), BigDecimal.ONE, BigDecimal.ZERO), a, b))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new NoiseGradePolicy(18, 24, four, b, a))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
