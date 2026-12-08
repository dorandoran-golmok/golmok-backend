package com.golmok.domain.model.noise;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.exception.InvalidNoiseReadingException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoiseReadingTest {

  private static final Instant HOUR = NoiseCalendar.hourOf(LocalDateTime.parse("2026-11-23T21:07"));

  static NoiseReading reading(String serial, Instant hour, String avg, int dataNo, String collected) {
    return new NoiseReading(
        serial,
        hour,
        avg == null ? null : new BigDecimal(avg),
        avg == null ? null : new BigDecimal(avg).add(BigDecimal.TEN),
        avg == null ? null : new BigDecimal(avg),
        dataNo,
        NoiseSource.API,
        collected == null ? null : Instant.parse(collected));
  }

  @Test
  @DisplayName("KST 21:07 측정은 21:00 KST 정시(12:00Z)로 묶는다")
  void hourOfUsesKst() {
    assertThat(HOUR).isEqualTo(Instant.parse("2026-11-23T12:00:00Z"));
  }

  @Test
  @DisplayName("정시가 아닌 시각, 잘못된 DATA_NO, 시리얼, 범위 밖 값은 거부한다")
  void validation() {
    assertThatThrownBy(() -> reading("OC3CL200048", HOUR.plusSeconds(60), "50", 1, null))
        .isInstanceOf(InvalidNoiseReadingException.class);
    assertThatThrownBy(() -> reading("OC3CL200048", HOUR, "50", 3, null))
        .isInstanceOf(InvalidNoiseReadingException.class);
    assertThatThrownBy(() -> reading("bad serial", HOUR, "50", 1, null))
        .isInstanceOf(InvalidNoiseReadingException.class);
    assertThatThrownBy(() -> reading("OC3CL200048", HOUR, "-1", 1, null))
        .isInstanceOf(InvalidNoiseReadingException.class);
    assertThat(reading("OC3CL200048", HOUR, null, 1, null).hasAverage()).isFalse();
  }

  @Test
  @DisplayName("같은 센서·시간에서는 DATA_NO가 크고, 같으면 제공처 수집 시각이 늦은 값이 남는다")
  void latestPerSensorHour() {
    NoiseReading first = reading("OC3CL200048", HOUR, "50", 1, "2026-11-23T12:07:21Z");
    NoiseReading late = reading("OC3CL200048", HOUR, "51", 1, "2026-11-23T13:19:43Z");
    NoiseReading corrected = reading("OC3CL200048", HOUR, "52", 2, "2026-11-23T12:30:00Z");
    NoiseReading other = reading("V02Q1940390", HOUR, "60", 1, null);
    NoiseReading unregistered = reading("V02Q1949999", HOUR, "70", 2, null);

    assertThat(
            NoiseReadings.latestPerSensorHour(
                List.of(corrected, first, late, other, unregistered),
                Set.of("OC3CL200048", "V02Q1940390")))
        .containsExactlyInAnyOrder(corrected, other);
    assertThat(
            NoiseReadings.latestPerSensorHour(
                List.of(late, first), Set.of("OC3CL200048")))
        .containsExactly(late);
  }
}
