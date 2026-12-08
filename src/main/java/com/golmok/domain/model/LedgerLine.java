package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidJournalEntryException;

public record LedgerLine(int lineNo, Account account, EntrySide side, Money amount) {

  public LedgerLine {
    if (lineNo < 1) {
      throw new InvalidJournalEntryException("분개 번호는 1 이상이어야 합니다.");
    }
    if (account == null || side == null || amount == null) {
      throw new InvalidJournalEntryException("분개의 계정, 차대 구분, 금액은 필수입니다.");
    }
    if (!amount.isPositive()) {
      throw new InvalidJournalEntryException("분개 금액은 0원보다 커야 합니다.");
    }
  }

  public static LedgerLine debit(int lineNo, Account account, Money amount) {
    return new LedgerLine(lineNo, account, EntrySide.DEBIT, amount);
  }

  public static LedgerLine credit(int lineNo, Account account, Money amount) {
    return new LedgerLine(lineNo, account, EntrySide.CREDIT, amount);
  }

  public LedgerLine flipped() {
    return new LedgerLine(lineNo, account, side.opposite(), amount);
  }
}
