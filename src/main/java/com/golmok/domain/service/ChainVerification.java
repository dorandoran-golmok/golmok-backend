package com.golmok.domain.service;

public record ChainVerification(
    boolean intact, long verifiedUpToSeq, Long brokenAtSeq, String reason) {

  public static ChainVerification ok(long verifiedUpToSeq) {
    return new ChainVerification(true, verifiedUpToSeq, null, null);
  }

  public static ChainVerification broken(long verifiedUpToSeq, long brokenAtSeq, String reason) {
    return new ChainVerification(false, verifiedUpToSeq, brokenAtSeq, reason);
  }
}
