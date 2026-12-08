package com.golmok.domain.service;

import com.golmok.domain.model.ChainTail;
import com.golmok.domain.model.JournalEntry;
import java.util.List;

public final class ChainVerifier {

  private final ChainHasher hasher;

  public ChainVerifier(ChainHasher hasher) {
    this.hasher = hasher;
  }

  public ChainVerification verify(List<JournalEntry> entriesFromFirst, long upToSeq) {
    String expectedPrevHash = ChainTail.GENESIS_HASH;
    long expectedSeq = 1L;
    for (JournalEntry entry : entriesFromFirst) {
      if (entry.getSeq() > upToSeq) {
        break;
      }
      long verified = expectedSeq - 1;
      if (entry.getSeq() != expectedSeq) {
        return ChainVerification.broken(verified, expectedSeq, "순번 " + expectedSeq + "이(가) 비어 있습니다.");
      }
      if (!expectedPrevHash.equals(entry.getPrevHash())) {
        return ChainVerification.broken(verified, expectedSeq, "앞 전표의 해시와 이어지지 않습니다.");
      }
      if (!hasher.recompute(entry).equals(entry.getHash())) {
        return ChainVerification.broken(verified, expectedSeq, "저장된 해시와 재계산한 해시가 다릅니다.");
      }
      expectedPrevHash = entry.getHash();
      expectedSeq++;
    }
    if (expectedSeq - 1 < upToSeq) {
      return ChainVerification.broken(expectedSeq - 1, expectedSeq, "순번 " + expectedSeq + "이(가) 비어 있습니다.");
    }
    return ChainVerification.ok(upToSeq);
  }
}
