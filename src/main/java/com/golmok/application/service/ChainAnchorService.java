package com.golmok.application.service;

import com.golmok.application.port.in.RecordAnchorUseCase;
import com.golmok.application.port.out.AnchorPublisherPort;
import com.golmok.application.port.out.ChainAnchorRepositoryPort;
import com.golmok.application.port.out.ChainTailPort;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.ChainAnchor;
import com.golmok.domain.model.ChainTail;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChainAnchorService implements RecordAnchorUseCase {

  private final ChainTailPort chainTailPort;
  private final ChainAnchorRepositoryPort chainAnchorRepositoryPort;
  private final AnchorPublisherPort anchorPublisherPort;
  private final Clock clock;

  @Override
  @Transactional
  public ChainAnchor recordAnchor(LocalDate anchorDate) {
    ChainTail tail = chainTailPort.read();
    ChainAnchor anchor = new ChainAnchor(anchorDate, tail.lastSeq(), tail.lastHash(), clock.instant());
    if (!chainAnchorRepositoryPort.saveIfAbsent(anchor)) {
      log.info("chain anchor for {} already exists", anchorDate);
      return chainAnchorRepositoryPort.findByDate(anchorDate).orElseThrow();
    }
    anchorPublisherPort.publish(anchor);
    log.info("chain anchor recorded: date={}, seq={}, hash={}", anchorDate, tail.lastSeq(), tail.lastHash());
    return anchor;
  }

  @Override
  @Transactional(readOnly = true)
  public PageResult<ChainAnchor> getAnchors(int page, int size) {
    return chainAnchorRepositoryPort.findPage(page, size);
  }
}
