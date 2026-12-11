package com.golmok.adapter.in.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.in.GradeNoiseUseCase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class NoiseGradeSchedulerTest {

  @Test
  void gradesTheDayTwoDaysAgoInKst() {
    List<LocalDate> graded = new ArrayList<>();
    GradeNoiseUseCase useCase =
        date -> {
          graded.add(date);
          return List.of();
        };
    Clock clock = Clock.fixed(Instant.parse("2026-12-10T15:30:00Z"), ZoneOffset.UTC);
    NoiseGradeScheduler scheduler = new NoiseGradeScheduler(useCase, clock);
    ReflectionTestUtils.setField(scheduler, "gradeDelayDays", 2);

    scheduler.gradeSettledDay();

    assertThat(graded).containsExactly(LocalDate.of(2026, 12, 9));
  }
}
