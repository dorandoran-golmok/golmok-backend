package com.golmok.application.service;

import com.golmok.application.port.in.GetFundSummaryUseCase;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.application.port.out.JournalEntryRepositoryPort.EntryStats;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.exception.InvalidJournalEntryException;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.AccountTotal;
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

  private final JournalEntryRepositoryPort journalEntryRepositoryPort;
  private final AlleyGuard alleyGuard;

  @Override
  public FundSummary getSummary(long alleyId) {
    alleyGuard.requireExists(alleyId);
    List<AccountTotal> totals = journalEntryRepositoryPort.sumByAccount(alleyId);
    long balance =
        totals.stream()
            .filter(total -> total.account() == Account.FUND_DEPOSIT)
            .mapToLong(AccountTotal::balance)
            .sum();
    EntryStats stats = journalEntryRepositoryPort.statsByAlley(alleyId);
    return new FundSummary(
        alleyId, balance, stats.entryCount(), stats.lastTransactedOn(), totals);
  }

  @Override
  public PageResult<JournalEntry> getEntries(
      long alleyId, LocalDate from, LocalDate to, int page, int size) {
    alleyGuard.requireExists(alleyId);
    LocalDate lower = from == null ? LocalDate.of(1, 1, 1) : from;
    LocalDate upper = to == null ? LocalDate.of(9999, 12, 31) : to;
    if (lower.isAfter(upper)) {
      throw new InvalidJournalEntryException("조회 시작일이 종료일보다 늦습니다.");
    }
    return journalEntryRepositoryPort.findPageByAlley(alleyId, lower, upper, page, size);
  }
}
