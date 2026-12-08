package com.golmok.domain.model;

public enum Account {
  FUND_DEPOSIT(AccountType.ASSET, "기금 예치금"),
  MERCHANT_CONTRIBUTION(AccountType.REVENUE, "상인 분담금"),
  FINANCIAL_INSTITUTION_CONTRIBUTION(AccountType.REVENUE, "금융기관 출연금"),
  SEOUL_MATCHING(AccountType.REVENUE, "서울시 매칭"),
  OPEN_RESTROOM(AccountType.EXPENSE, "개방화장실"),
  CLEANING(AccountType.EXPENSE, "청소"),
  SOUNDPROOFING(AccountType.EXPENSE, "방음");

  private final AccountType type;
  private final String displayName;

  Account(AccountType type, String displayName) {
    this.type = type;
    this.displayName = displayName;
  }

  public AccountType type() {
    return type;
  }

  public String code() {
    return name();
  }

  public String displayName() {
    return displayName;
  }

  public boolean isRevenue() {
    return type == AccountType.REVENUE;
  }

  public boolean isExpense() {
    return type == AccountType.EXPENSE;
  }
}
