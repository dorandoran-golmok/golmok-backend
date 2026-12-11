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
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class LedgerImmutabilityTest extends IntegrationTestSupport {

  private static final String ZERO_HASH = "0".repeat(64);

  @Autowired TransactionTemplate transactionTemplate;
  @Autowired JournalEntryRepositoryPort journalEntryRepositoryPort;
  @Autowired ChainTailPort chainTailPort;
  @Autowired ChainHasher chainHasher;

  private final JdbcTemplate ownerJdbc = ownerJdbc();

  @BeforeEach
  void setUp() {
    LedgerTestCleaner.reset(ownerJdbc);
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
                      LocalDate.parse("2026-12-01"),
                      Account.MERCHANT_CONTRIBUTION,
                      Money.won(150_000),
                      "12월 상인 분담금",
                      null,
                      "council-01"),
                  tail);
          JournalEntry saved = journalEntryRepositoryPort.append(chained);
          chainTailPort.advance(new ChainTail(saved.getSeq(), saved.getHash()));
          return saved;
        });
  }

  private void insertRawEntry(long seq, String transactedOn, String recordedBy, String approvedBy) {
    ownerJdbc.update(
        "INSERT INTO journal_entry (seq, alley_id, occurred_at, transacted_on, recorded_by, approved_by, prev_hash, hash) "
            + "VALUES (?, 1, '2026-12-08T03:00:00Z', ?::date, ?, ?, ?, ?)",
        seq,
        transactedOn,
        recordedBy,
        approvedBy,
        ZERO_HASH,
        String.format("%064x", seq));
  }

  @Test
  @DisplayName("DB에서 다시 읽은 전표로 재계산한 해시가 저장된 해시와 같다")
  void roundTripKeepsHash() {
    JournalEntry saved = appendOne();

    JournalEntry reloaded = journalEntryRepositoryPort.findBySeq(saved.getSeq()).orElseThrow();

    assertThat(reloaded.getTransactedOn()).isEqualTo(LocalDate.parse("2026-12-01"));
    assertThat(reloaded.getRecordedBy()).isEqualTo("council-01");
    assertThat(reloaded.getApprovedBy()).isNull();
    assertThat(chainHasher.recompute(reloaded)).isEqualTo(saved.getHash());
    assertThat(saved.getHash())
        .isEqualTo("a9413f1a3ecf0975cfb1b50935b9bc9a27dd7d625bf797952fc2b1e1302ca0c7");
    assertThat(chainTailPort.read()).isEqualTo(new ChainTail(1L, saved.getHash()));
  }

  @Test
  @DisplayName("소유자 계정으로도 journal_entry를 직접 UPDATE하면 트리거가 막는다")
  void updateJournalEntryIsRejected() {
    appendOne();

    assertThatThrownBy(() -> ownerJdbc.update("UPDATE journal_entry SET memo = '변조' WHERE seq = 1"))
        .isInstanceOf(DataAccessException.class)
        .hasMessageContaining("append-only");
  }

  @Test
  @DisplayName("ledger_line UPDATE·DELETE와 journal_entry DELETE·TRUNCATE도 막는다")
  void otherMutationsAreRejected() {
    appendOne();

    assertThatThrownBy(() -> ownerJdbc.update("UPDATE ledger_line SET amount = 1"))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> ownerJdbc.update("DELETE FROM ledger_line"))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> ownerJdbc.update("DELETE FROM journal_entry"))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> ownerJdbc.execute("TRUNCATE journal_entry CASCADE"))
        .isInstanceOf(DataAccessException.class);
    assertThat(ownerJdbc.queryForObject("SELECT count(*) FROM ledger_line", Long.class))
        .isEqualTo(2L);
  }

  @Test
  @DisplayName("기록자·승인자 CHECK: 같은 사람, 구분자 |, 줄바꿈, 빈 기록자는 DB가 거부한다")
  void actorChecks() {
    insertRawEntry(1, "2026-12-08", "council-01", null);
    insertRawEntry(2, "2026-12-08", "council-01", "council-02");

    assertThatThrownBy(() -> insertRawEntry(3, "2026-12-08", "council-01", "council-01"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_journal_entry_maker_checker");
    assertThatThrownBy(() -> insertRawEntry(3, "2026-12-08", "council|1", null))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_journal_entry_recorded_by");
    assertThatThrownBy(() -> insertRawEntry(3, "2026-12-08", "council-01", "council\n2"))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_journal_entry_approved_by");
    assertThatThrownBy(() -> insertRawEntry(3, "2026-12-08", "", null))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_journal_entry_recorded_by");
  }

  @Test
  @DisplayName("거래일이 발생 시각의 KST 날짜보다 미래면 DB가 거부한다")
  void transactedOnCheck() {
    insertRawEntry(1, "2026-12-08", "council-01", null);

    assertThatThrownBy(() -> insertRawEntry(2, "2026-12-09", "council-01", null))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_journal_entry_transacted_on");
  }
}
