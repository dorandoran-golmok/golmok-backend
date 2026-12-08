package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.ChainTailPort;
import com.golmok.domain.model.ChainTail;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ChainTailPersistenceAdapter implements ChainTailPort {

  private final ChainTailJpaRepository chainTailJpaRepository;
  private final Clock clock;

  @Override
  public ChainTail lockForAppend() {
    ChainTailJpaEntity tail = loadForUpdate();
    return new ChainTail(tail.getLastSeq(), tail.getLastHash());
  }

  @Override
  public ChainTail read() {
    ChainTailJpaEntity tail =
        chainTailJpaRepository
            .findById(ChainTailJpaEntity.SINGLE_ROW_ID)
            .orElseThrow(() -> new IllegalStateException("chain_tail 행이 없습니다."));
    return new ChainTail(tail.getLastSeq(), tail.getLastHash());
  }

  @Override
  public void advance(ChainTail tail) {
    ChainTailJpaEntity entity = loadForUpdate();
    if (tail.lastSeq() != entity.getLastSeq() + 1) {
      throw new IllegalStateException("체인 끝은 한 칸씩만 전진할 수 있습니다.");
    }
    entity.advance(tail.lastSeq(), tail.lastHash(), clock.instant());
  }

  private ChainTailJpaEntity loadForUpdate() {
    return chainTailJpaRepository
        .findForUpdate()
        .orElseThrow(() -> new IllegalStateException("chain_tail 행이 없습니다."));
  }
}
