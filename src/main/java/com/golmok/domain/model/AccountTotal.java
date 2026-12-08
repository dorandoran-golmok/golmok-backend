package com.golmok.domain.model;

public record AccountTotal(Account account, Money debit, Money credit) {

  public long balance() {
    long net = debit.value() - credit.value();
    return account.type().normalSide() == EntrySide.DEBIT ? net : -net;
  }
}
