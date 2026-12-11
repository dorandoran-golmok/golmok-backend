package com.golmok.adapter.in.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.in.GradeNoiseUseCase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.test.util.ReflectionTestUtils;

class NoiseGradeSchedulerTest {

  @Test
  void gradesYesterdayInKst() {
    List<LocalDate> graded = new ArrayList<>();
    GradeNoiseUseCase useCase =
        date -> {
          graded.add(date);
          return List.of();
        };
    Clock clock = Clock.fixed(Instant.parse("2026-12-10T15:50:00Z"), ZoneOffset.UTC);
    NoiseGradeScheduler scheduler = new NoiseGradeScheduler(useCase, clock);
    ReflectionTestUtils.setField(scheduler, "gradeDelayDays", 1);

    scheduler.gradeSettledDay();

    assertThat(graded).containsExactly(LocalDate.of(2026, 12, 10));
  }

  @Test
  void nightlyOrderIsRefetchThenGrade() throws Exception {
    Scheduled grade = NoiseGradeScheduler.class.getMethod("gradeSettledDay").getAnnotation(Scheduled.class);
    Scheduled yesterday =
        NoiseCollectScheduler.class.getMethod("refetchYesterday").getAnnotation(Scheduled.class);
    Scheduled dayBefore =
        NoiseCollectScheduler.class
            .getMethod("refetchDayBeforeYesterday")
            .getAnnotation(Scheduled.class);
    Value delay =
        NoiseGradeScheduler.class.getDeclaredField("gradeDelayDays").getAnnotation(Value.class);

    assertThat(dayBefore.cron()).isEqualTo("${golmok.sdot.collector.refetch-cron:0 5 0 * * *}");
    assertThat(yesterday.cron()).isEqualTo("${golmok.sdot.collector.yesterday-cron:0 35 0 * * *}");
    assertThat(grade.cron()).isEqualTo("${golmok.noise.grade-cron:0 50 0 * * *}");
    assertThat(delay.value()).isEqualTo("${golmok.noise.grade-delay-days:1}");
    assertThat(List.of(grade.zone(), yesterday.zone(), dayBefore.zone())).containsOnly("Asia/Seoul");
    assertThat(
            NoiseCollectScheduler.class
                .getMethod("refetchYesterday")
                .getAnnotation(SchedulerLock.class)
                .name())
        .isEqualTo("sdot-refetch-yesterday");
  }
}
