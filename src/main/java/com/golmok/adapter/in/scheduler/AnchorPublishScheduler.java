package com.golmok.adapter.in.scheduler;

import com.golmok.application.port.in.PublishAnchorUseCase;
import com.golmok.application.port.in.PublishAnchorUseCase.RetryResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnchorPublishScheduler {

  private final PublishAnchorUseCase publishAnchorUseCase;

  @Scheduled(cron = "0 10 * * * *", zone = "Asia/Seoul")
  @SchedulerLock(name = "anchor-publish-retry", lockAtMostFor = "PT20M", lockAtLeastFor = "PT1M")
  public void retryUnpublished() {
    try {
      RetryResult result = publishAnchorUseCase.retryUnpublished();
      if (result.attempted() > 0) {
        log.info("앵커 재발행 attempted={} published={}", result.attempted(), result.published());
      }
    } catch (RuntimeException e) {
      log.warn("앵커 재발행 스케줄 실패 error={}", e.getClass().getSimpleName());
    }
  }
}
