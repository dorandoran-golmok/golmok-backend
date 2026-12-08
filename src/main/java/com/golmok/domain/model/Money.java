package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidMoneyException;

public final class Money implements Comparable<Money> {

  public static final Money ZERO = new Money(0L);

  private final long amount;

  private Money(long amount) {
    if (amount < 0) {
      throw new InvalidMoneyException("금액은 0원 이상이어야 합니다. 입력값: " + amount);
    }
    this.amount = amount;
  }

  public static Money won(long amount) {
    return amount == 0L ? ZERO : new Money(amount);
  }

  public Money plus(Money other) {
    requireNonNull(other);
    try {
      return won(Math.addExact(amount, other.amount));
    } catch (ArithmeticException e) {
      throw new InvalidMoneyException("금액 합계가 표현 범위를 넘었습니다.");
    }
  }

  public Money minus(Money other) {
    requireNonNull(other);
    if (amount < other.amount) {
      throw new InvalidMoneyException("차감 결과가 0원보다 작습니다.");
    }
    return won(amount - other.amount);
  }

  public boolean isPositive() {
    return amount > 0;
  }

  public boolean isGreaterThanOrEqual(Money other) {
    requireNonNull(other);
    return amount >= other.amount;
  }

  public long value() {
    return amount;
  }

  private static void requireNonNull(Money other) {
    if (other == null) {
      throw new InvalidMoneyException("금액은 null일 수 없습니다.");
    }
  }

  @Override
  public int compareTo(Money other) {
    return Long.compare(amount, other.amount);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Money money)) {
      return false;
    }
    return amount == money.amount;
  }

  @Override
  public int hashCode() {
    return Long.hashCode(amount);
  }

  @Override
  public String toString() {
    return amount + " KRW";
  }
}
