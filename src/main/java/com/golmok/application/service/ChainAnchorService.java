package com.golmok.application.service;

import com.golmok.application.port.in.PublishAnchorUseCase;
import com.golmok.application.port.in.RecordAnchorUseCase;
import com.golmok.application.port.out.ChainAnchorRepositoryPort;
import com.golmok.application.port.out.ChainTailPort;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.ChainAnchor;
import com.golmok.domain.model.ChainTail;
import java.time.Clock;
import java.time.LocalDate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
public class ChainAnchorService implements RecordAnchorUseCase {

  private final ChainTailPort chainTailPort;
  private final ChainAnchorRepositoryPort chainAnchorRepositoryPort;
  private final PublishAnchorUseCase publishAnchorUseCase;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  public ChainAnchorService(
      ChainTailPort chainTailPort,
      ChainAnchorRepositoryPort chainAnchorRepositoryPort,
      PublishAnchorUseCase publishAnchorUseCase,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.chainTailPort = chainTailPort;
    this.chainAnchorRepositoryPort = chainAnchorRepositoryPort;
    this.publishAnchorUseCase = publishAnchorUseCase;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  @Override
  public ChainAnchor recordAnchor(LocalDate anchorDate) {
    ChainAnchor anchor = transactionTemplate.execute(status -> save(anchorDate));
    publishAnchorUseCase.publish(anchor);
    return chainAnchorRepositoryPort.findByDate(anchorDate).orElse(anchor);
  }

  private ChainAnchor save(LocalDate anchorDate) {
    ChainTail tail = chainTailPort.read();
    ChainAnchor anchor = new ChainAnchor(anchorDate, tail.lastSeq(), tail.lastHash(), clock.instant());
    if (!chainAnchorRepositoryPort.saveIfAbsent(anchor)) {
      log.info("chain anchor for {} already exists", anchorDate);
      return chainAnchorRepositoryPort.findByDate(anchorDate).orElseThrow();
    }
    log.info("chain anchor recorded: date={}, seq={}, hash={}", anchorDate, tail.lastSeq(), tail.lastHash());
    return anchor;
  }

  @Override
  @Transactional(readOnly = true)
  public PageResult<ChainAnchor> getAnchors(int page, int size) {
    return chainAnchorRepositoryPort.findPage(page, size);
  }
}
