package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.in.VerifyReceiptUseCase.ReceiptVerification;
import java.util.Map;

public record ReceiptVerificationResponse(
    String receiptNo,
    boolean valid,
    JournalEntryResponse entry,
    HashCheck hashCheck,
    ChainCheck chainCheck,
    ChainTailResponse currentChainTail) {

  public static ReceiptVerificationResponse from(ReceiptVerification verification, Map<String, String> names) {
    return new ReceiptVerificationResponse(
        verification.receiptNo(),
        verification.valid(),
        JournalEntryResponse.from(verification.entry(), names),
        new HashCheck(
            verification.receiptHashPrefixMatches(),
            verification.entry().getHash(),
            verification.recomputedHash(),
            verification.hashMatches(),
            verification.canonical()),
        new ChainCheck(
            verification.chain().intact(),
            verification.chain().verifiedUpToSeq(),
            verification.chain().brokenAtSeq(),
            verification.chain().reason()),
        new ChainTailResponse(verification.currentTail().lastSeq(), verification.currentTail().lastHash()));
  }

  public record HashCheck(
      boolean receiptHashPrefixMatches,
      String storedHash,
      String recomputedHash,
      boolean matches,
      String canonical) {}

  public record ChainCheck(boolean intact, long verifiedUpToSeq, Long brokenAtSeq, String reason) {}

  public record ChainTailResponse(long seq, String hash) {}
}
