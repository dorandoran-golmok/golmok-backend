package com.golmok.adapter.in.scheduler;

import com.golmok.application.port.in.CollectNoiseUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "golmok.sdot.collector.enabled", havingValue = "true", matchIfMissing = true)
public class NoiseCollectScheduler {

  private final CollectNoiseUseCase collectNoiseUseCase;

  @Scheduled(cron = "${golmok.sdot.collector.cron:0 25 * * * *}", zone = ChainAnchorScheduler.ZONE)
  @SchedulerLock(name = "sdot-collect", lockAtMostFor = "PT20M", lockAtLeastFor = "PT1M")
  public void collect() {
    try {
      collectNoiseUseCase.collectRecent();
    } catch (RuntimeException e) {
      log.warn("S-DoT 수집 스케줄 실패 error={}", e.getClass().getSimpleName());
    }
  }

  @Scheduled(
      cron = "${golmok.sdot.collector.yesterday-cron:0 35 0 * * *}",
      zone = ChainAnchorScheduler.ZONE)
  @SchedulerLock(name = "sdot-refetch-yesterday", lockAtMostFor = "PT14M", lockAtLeastFor = "PT1M")
  public void refetchYesterday() {
    refetch(1);
  }

  @Scheduled(
      cron = "${golmok.sdot.collector.refetch-cron:0 5 0 * * *}",
      zone = ChainAnchorScheduler.ZONE)
  @SchedulerLock(name = "sdot-refetch", lockAtMostFor = "PT25M", lockAtLeastFor = "PT1M")
  public void refetchDayBeforeYesterday() {
    refetch(2);
  }

  private void refetch(int daysAgo) {
    try {
      collectNoiseUseCase.collectDay(daysAgo);
    } catch (RuntimeException e) {
      log.warn("S-DoT 재조회 스케줄 실패 daysAgo={} error={}", daysAgo, e.getClass().getSimpleName());
    }
  }
}
