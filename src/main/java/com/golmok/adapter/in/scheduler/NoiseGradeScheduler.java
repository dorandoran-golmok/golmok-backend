package com.golmok.adapter.in.scheduler;

import com.golmok.application.port.in.GradeNoiseUseCase;
import com.golmok.domain.model.noise.NoiseCalendar;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NoiseGradeScheduler {

  private final GradeNoiseUseCase gradeNoiseUseCase;
  private final Clock clock;

  @Value("${golmok.noise.grade-delay-days:1}")
  private int gradeDelayDays;

  @Scheduled(cron = "${golmok.noise.grade-cron:0 50 0 * * *}", zone = ChainAnchorScheduler.ZONE)
  @SchedulerLock(name = "noise-daily-grade", lockAtMostFor = "PT10M", lockAtLeastFor = "PT1M")
  public void gradeSettledDay() {
    LocalDate target = LocalDate.now(clock.withZone(NoiseCalendar.ZONE)).minusDays(gradeDelayDays);
    try {
      gradeNoiseUseCase.gradeDay(target);
    } catch (RuntimeException e) {
      log.warn("소음 등급 계산 실패 date={} error={}", target, e.getClass().getSimpleName());
    }
  }
}
