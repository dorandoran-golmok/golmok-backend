package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.in.GetFundSummaryUseCase.FundSummary;
import com.golmok.application.port.in.GetFundSummaryUseCase.PeriodTotals;
import com.golmok.domain.model.AccountTotal;
import java.time.LocalDate;
import java.util.List;

public record FundSummaryResponse(
    long alleyId,
    long balance,
    long entryCount,
    LocalDate lastTransactedOn,
    List<AccountTotalResponse> accounts,
    PeriodResponse period,
    boolean demoData) {

  public static FundSummaryResponse from(FundSummary summary, boolean demoData) {
    return new FundSummaryResponse(
        summary.alleyId(),
        summary.balance(),
        summary.entryCount(),
        summary.lastTransactedOn(),
        summary.accounts().stream().map(AccountTotalResponse::from).toList(),
        PeriodResponse.from(summary.period()),
        demoData);
  }

  public record AccountTotalResponse(
      String account, String accountName, String type, long debit, long credit, long balance) {

    static AccountTotalResponse from(AccountTotal total) {
      return new AccountTotalResponse(
          total.account().code(),
          total.account().displayName(),
          total.account().type().name(),
          total.debit().value(),
          total.credit().value(),
          total.balance());
    }
  }

  public record PeriodResponse(
      LocalDate from,
      LocalDate to,
      long depositTotal,
      long expenseTotal,
      long depositReversal,
      long expenseReversal,
      long reversalTotal,
      long netDeposit,
      long netExpense) {

    static PeriodResponse from(PeriodTotals period) {
      return new PeriodResponse(
          period.from(),
          period.to(),
          period.depositTotal(),
          period.expenseTotal(),
          period.depositReversal(),
          period.expenseReversal(),
          period.reversalTotal(),
          period.netDeposit(),
          period.netExpense());
    }
  }
}
