package com.golmok.domain.model.noise;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.domain.model.noise.NoiseReadingSelection.DropReason;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NoiseReadingSelectionTest {

  private static final LocalDateTime HOUR = LocalDateTime.parse("2026-11-28T20:00");
  private static final Set<String> SENSORS = Set.of("SENSORA0001", "SENSORB0001");

  private static NoiseReading row(
      String serial, SensingFormat format, int minute, String avg, Duration lag) {
    LocalDateTime measured = HOUR.plusMinutes(minute);
    return new NoiseReading(
        serial,
        NoiseCalendar.hourOf(HOUR),
        null,
        new BigDecimal(avg),
        new BigDecimal(avg),
        1,
        NoiseSource.CSV,
        measured.plus(lag).atZone(NoiseCalendar.ZONE).toInstant(),
        format,
        measured.atZone(NoiseCalendar.ZONE).toInstant());
  }

  @Test
  void colonBeatsDashAndDashFillsEmptyCellWithoutLagLimit() {
    var result =
        new NoiseReadingSelection(null)
            .select(
                List.of(
                    row("SENSORA0001", SensingFormat.DASH, 7, "70", Duration.ofMinutes(90)),
                    row("SENSORA0001", SensingFormat.COLON, 7, "50", Duration.ofMinutes(1)),
                    row("SENSORB0001", SensingFormat.DASH, 0, "58", Duration.ofHours(23)),
                    row("OTHERSENSOR1", SensingFormat.COLON, 7, "90", Duration.ZERO)),
                SENSORS);

    assertThat(result.kept())
        .extracting(NoiseReading::sensorSerial, reading -> reading.noiseAvg().toPlainString())
        .containsExactlyInAnyOrder(
            org.assertj.core.groups.Tuple.tuple("SENSORA0001", "50"),
            org.assertj.core.groups.Tuple.tuple("SENSORB0001", "58"));
    assertThat(result.dropped())
        .isEqualTo(Map.of(DropReason.COLON_DUPLICATE, 1L, DropReason.UNREGISTERED, 1L));
  }

  @Test
  void optionalLagLimitDropsLateDash() {
    var result =
        new NoiseReadingSelection(Duration.ofHours(2))
            .select(
                List.of(
                    row("SENSORA0001", SensingFormat.DASH, 7, "55", Duration.ofMinutes(80)),
                    row("SENSORB0001", SensingFormat.DASH, 0, "58", Duration.ofHours(13))),
                SENSORS);

    assertThat(result.kept()).extracting(NoiseReading::sensorSerial).containsExactly("SENSORA0001");
    assertThat(result.dropped()).isEqualTo(Map.of(DropReason.TOO_LATE, 1L));
  }

  @Test
  void sameFormatDuplicatesKeepLatestCollected() {
    var result =
        new NoiseReadingSelection(null)
            .select(
                List.of(
                    row("SENSORA0001", SensingFormat.DASH, 7, "55", Duration.ofHours(1)),
                    row("SENSORA0001", SensingFormat.DASH, 7, "57", Duration.ofHours(5))),
                SENSORS);

    assertThat(result.kept()).singleElement().extracting(r -> r.noiseAvg().toPlainString()).isEqualTo("57");
    assertThat(result.dropped()).isEqualTo(Map.of(DropReason.SUPERSEDED, 1L));
  }
}
