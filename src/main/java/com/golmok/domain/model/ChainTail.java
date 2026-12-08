package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidJournalEntryException;

public record ChainTail(long lastSeq, String lastHash) {

  public static final String GENESIS_HASH = "0".repeat(64);

  public ChainTail {
    if (lastSeq < 0) {
      throw new InvalidJournalEntryException("체인 끝 순번은 0 이상이어야 합니다.");
    }
    if (!LedgerText.isHex64(lastHash)) {
      throw new InvalidJournalEntryException("체인 끝 해시 형식이 올바르지 않습니다.");
    }
  }

  public static ChainTail genesis() {
    return new ChainTail(0L, GENESIS_HASH);
  }

  public long nextSeq() {
    return lastSeq + 1;
  }
}
