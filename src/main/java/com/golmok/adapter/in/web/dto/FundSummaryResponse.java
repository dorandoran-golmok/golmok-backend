package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.in.GetFundSummaryUseCase.FundSummary;
import com.golmok.domain.model.AccountTotal;
import java.time.LocalDate;
import java.util.List;

public record FundSummaryResponse(
    long alleyId,
    long balance,
    long entryCount,
    LocalDate lastTransactedOn,
    List<AccountTotalResponse> accounts) {

  public static FundSummaryResponse from(FundSummary summary) {
    return new FundSummaryResponse(
        summary.alleyId(),
        summary.balance(),
        summary.entryCount(),
        summary.lastTransactedOn(),
        summary.accounts().stream().map(AccountTotalResponse::from).toList());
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
}
