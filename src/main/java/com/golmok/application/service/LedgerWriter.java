package com.golmok.application.service;

import com.golmok.application.port.out.ChainTailPort;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.domain.exception.InsufficientFundException;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.AccountTotal;
import com.golmok.domain.model.ChainTail;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.service.ChainHasher;
import java.time.Clock;
import java.time.Instant;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class LedgerWriter {

  private final ChainTailPort chainTailPort;
  private final JournalEntryRepositoryPort journalEntryRepositoryPort;
  private final ChainHasher chainHasher;
  private final Clock clock;

  @Transactional(propagation = Propagation.MANDATORY)
  public JournalEntry append(Function<Instant, JournalEntry> draftFactory) {
    ChainTail tail = chainTailPort.lockForAppend();
    JournalEntry draft = draftFactory.apply(clock.instant());
    ensureFundNotNegative(draft);
    JournalEntry saved = journalEntryRepositoryPort.append(chainHasher.chain(draft, tail));
    chainTailPort.advance(new ChainTail(saved.getSeq(), saved.getHash()));
    return saved;
  }

  private void ensureFundNotNegative(JournalEntry draft) {
    long change = draft.netDebitOf(Account.FUND_DEPOSIT);
    if (change >= 0) {
      return;
    }
    long balance = fundBalance(draft.getAlleyId());
    if (balance + change < 0) {
      throw new InsufficientFundException(
          "기금 잔액이 부족합니다. 잔액: " + balance + "원, 필요: " + (-change) + "원");
    }
  }

  private long fundBalance(long alleyId) {
    return journalEntryRepositoryPort.sumByAccount(alleyId).stream()
        .filter(total -> total.account() == Account.FUND_DEPOSIT)
        .mapToLong(AccountTotal::balance)
        .sum();
  }
}
