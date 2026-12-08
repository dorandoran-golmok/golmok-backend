package com.golmok.application.port.in;

import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.AccountTotal;
import com.golmok.domain.model.JournalEntry;
import java.time.LocalDate;
import java.util.List;

public interface GetFundSummaryUseCase {

  FundSummary getSummary(long alleyId, LocalDate from, LocalDate to);

  PageResult<JournalEntry> getEntries(
      long alleyId, LocalDate from, LocalDate to, int page, int size);

  record FundSummary(
      long alleyId,
      long balance,
      long entryCount,
      LocalDate lastTransactedOn,
      List<AccountTotal> accounts,
      PeriodTotals period) {}

  record PeriodTotals(
      LocalDate from,
      LocalDate to,
      long depositTotal,
      long expenseTotal,
      long depositReversal,
      long expenseReversal) {

    public long reversalTotal() {
      return depositReversal + expenseReversal;
    }

    public long netDeposit() {
      return depositTotal - depositReversal;
    }

    public long netExpense() {
      return expenseTotal - expenseReversal;
    }
  }
}
