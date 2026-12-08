package com.golmok.application.service;

import com.golmok.application.port.in.GetFundSummaryUseCase;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.application.port.out.JournalEntryRepositoryPort.EntryStats;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.exception.InvalidJournalEntryException;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.AccountTotal;
import com.golmok.domain.model.AccountType;
import com.golmok.domain.model.JournalEntry;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FundQueryService implements GetFundSummaryUseCase {

  private static final LocalDate MIN_DATE = LocalDate.of(1, 1, 1);
  private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

  private final JournalEntryRepositoryPort journalEntryRepositoryPort;
  private final AlleyGuard alleyGuard;

  @Override
  public FundSummary getSummary(long alleyId, LocalDate from, LocalDate to) {
    alleyGuard.requireExists(alleyId);
    requireOrdered(from, to);
    List<AccountTotal> totals = journalEntryRepositoryPort.sumByAccount(alleyId);
    long balance =
        totals.stream()
            .filter(total -> total.account() == Account.FUND_DEPOSIT)
            .mapToLong(AccountTotal::balance)
            .sum();
    List<AccountTotal> originals =
        journalEntryRepositoryPort.sumOriginalsByAccount(alleyId, lower(from), upper(to));
    List<AccountTotal> reversals =
        journalEntryRepositoryPort.sumReversalsByAccount(alleyId, lower(from), upper(to));
    EntryStats stats = journalEntryRepositoryPort.statsByAlley(alleyId);
    return new FundSummary(
        alleyId,
        balance,
        stats.entryCount(),
        stats.lastTransactedOn(),
        totals,
        new PeriodTotals(
            from,
            to,
            sumOfType(originals, AccountType.REVENUE),
            sumOfType(originals, AccountType.EXPENSE),
            -sumOfType(reversals, AccountType.REVENUE),
            -sumOfType(reversals, AccountType.EXPENSE)));
  }

  @Override
  public PageResult<JournalEntry> getEntries(
      long alleyId, LocalDate from, LocalDate to, int page, int size) {
    alleyGuard.requireExists(alleyId);
    requireOrdered(from, to);
    return journalEntryRepositoryPort.findPageByAlley(alleyId, lower(from), upper(to), page, size);
  }

  private static long sumOfType(List<AccountTotal> totals, AccountType type) {
    return totals.stream()
        .filter(total -> total.account().type() == type)
        .mapToLong(AccountTotal::balance)
        .sum();
  }

  private static void requireOrdered(LocalDate from, LocalDate to) {
    if (from != null && to != null && from.isAfter(to)) {
      throw new InvalidJournalEntryException("조회 시작일이 종료일보다 늦습니다.");
    }
  }

  private static LocalDate lower(LocalDate from) {
    return from == null ? MIN_DATE : from;
  }

  private static LocalDate upper(LocalDate to) {
    return to == null ? MAX_DATE : to;
  }
}
