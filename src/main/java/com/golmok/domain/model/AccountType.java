package com.golmok.domain.model;

public enum AccountType {
  ASSET(EntrySide.DEBIT),
  REVENUE(EntrySide.CREDIT),
  EXPENSE(EntrySide.DEBIT);

  private final EntrySide normalSide;

  AccountType(EntrySide normalSide) {
    this.normalSide = normalSide;
  }

  public EntrySide normalSide() {
    return normalSide;
  }
}
