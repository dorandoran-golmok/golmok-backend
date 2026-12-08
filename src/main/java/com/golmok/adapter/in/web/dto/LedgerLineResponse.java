package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.LedgerLine;

public record LedgerLineResponse(
    int lineNo, String account, String accountName, String side, long amount) {

  public static LedgerLineResponse from(LedgerLine line) {
    return new LedgerLineResponse(
        line.lineNo(),
        line.account().code(),
        line.account().displayName(),
        line.side().name(),
        line.amount().value());
  }
}
