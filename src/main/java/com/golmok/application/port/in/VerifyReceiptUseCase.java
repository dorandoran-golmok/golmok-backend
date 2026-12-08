package com.golmok.application.port.in;

import com.golmok.domain.model.ChainTail;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.service.ChainVerification;

public interface VerifyReceiptUseCase {

  ReceiptVerification verify(String receiptNo);

  record ReceiptVerification(
      String receiptNo,
      JournalEntry entry,
      String canonical,
      String recomputedHash,
      boolean receiptHashPrefixMatches,
      boolean hashMatches,
      ChainVerification chain,
      ChainTail currentTail) {

    public boolean valid() {
      return receiptHashPrefixMatches && hashMatches && chain.intact();
    }
  }
}
