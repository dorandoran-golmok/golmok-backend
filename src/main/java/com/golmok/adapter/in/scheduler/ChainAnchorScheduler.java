package com.golmok.adapter.in.scheduler;

import com.golmok.application.port.in.RecordAnchorUseCase;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChainAnchorScheduler {

  static final String ZONE = "Asia/Seoul";

  private final RecordAnchorUseCase recordAnchorUseCase;
  private final Clock clock;

  @Scheduled(cron = "0 40 0 * * *", zone = ZONE)
  @SchedulerLock(name = "chain-anchor", lockAtMostFor = "PT10M", lockAtLeastFor = "PT1M")
  public void anchorDaily() {
    recordAnchorUseCase.recordAnchor(LocalDate.now(clock.withZone(ZoneId.of(ZONE))));
  }
}
