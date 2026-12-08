package com.golmok.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.application.port.out.ChainTailPort;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.ChainTail;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.Money;
import com.golmok.domain.service.ChainHasher;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class LedgerImmutabilityTest extends IntegrationTestSupport {

  @Autowired JdbcTemplate jdbcTemplate;
  @Autowired TransactionTemplate transactionTemplate;
  @Autowired JournalEntryRepositoryPort journalEntryRepositoryPort;
  @Autowired ChainTailPort chainTailPort;
  @Autowired ChainHasher chainHasher;

  @BeforeEach
  void setUp() {
    LedgerTestCleaner.reset(jdbcTemplate);
  }

  private JournalEntry appendOne() {
    return transactionTemplate.execute(
        status -> {
          ChainTail tail = chainTailPort.lockForAppend();
          JournalEntry chained =
              chainHasher.chain(
                  JournalEntry.deposit(
                      1L,
                      Instant.parse("2026-12-08T03:15:30.123456789Z"),
                      Account.MERCHANT_CONTRIBUTION,
                      Money.won(150_000),
                      "12월 상인 분담금",
                      null),
                  tail);
          JournalEntry saved = journalEntryRepositoryPort.append(chained);
          chainTailPort.advance(new ChainTail(saved.getSeq(), saved.getHash()));
          return saved;
        });
  }

  @Test
  @DisplayName("DB에서 다시 읽은 전표로 재계산한 해시가 저장된 해시와 같다")
  void roundTripKeepsHash() {
    JournalEntry saved = appendOne();

    JournalEntry reloaded = journalEntryRepositoryPort.findBySeq(saved.getSeq()).orElseThrow();

    assertThat(chainHasher.recompute(reloaded)).isEqualTo(saved.getHash());
    assertThat(chainTailPort.read()).isEqualTo(new ChainTail(1L, saved.getHash()));
  }

  @Test
  @DisplayName("journal_entry를 직접 UPDATE하면 트리거가 막는다")
  void updateJournalEntryIsRejected() {
    appendOne();

    assertThatThrownBy(() -> jdbcTemplate.update("UPDATE journal_entry SET memo = '변조' WHERE seq = 1"))
        .isInstanceOf(DataAccessException.class)
        .hasMessageContaining("append-only");
  }

  @Test
  @DisplayName("ledger_line UPDATE·DELETE와 journal_entry DELETE·TRUNCATE도 막는다")
  void otherMutationsAreRejected() {
    appendOne();

    assertThatThrownBy(() -> jdbcTemplate.update("UPDATE ledger_line SET amount = 1"))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM ledger_line"))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM journal_entry"))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbcTemplate.execute("TRUNCATE journal_entry CASCADE"))
        .isInstanceOf(DataAccessException.class);
    assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM ledger_line", Long.class))
        .isEqualTo(2L);
  }
}
