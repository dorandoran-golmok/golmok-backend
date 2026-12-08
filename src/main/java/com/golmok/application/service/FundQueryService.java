package com.golmok.application.service;

import com.golmok.application.port.in.GetFundSummaryUseCase;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.AccountTotal;
import com.golmok.domain.model.JournalEntry;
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
    return new FundSummary(alleyId, balance, totals);
  }

  @Override
  public PageResult<JournalEntry> getEntries(long alleyId, int page, int size) {
    alleyGuard.requireExists(alleyId);
    return journalEntryRepositoryPort.findPageByAlley(alleyId, page, size);
  }
}
