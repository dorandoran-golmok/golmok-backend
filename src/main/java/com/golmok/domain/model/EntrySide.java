package com.golmok.domain.model;

public enum EntrySide {
  DEBIT,
  CREDIT;

  public EntrySide opposite() {
    return this == DEBIT ? CREDIT : DEBIT;
  }
}
