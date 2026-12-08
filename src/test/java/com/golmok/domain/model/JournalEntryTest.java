package com.golmok.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.exception.InvalidJournalEntryException;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.exception.UnbalancedJournalEntryException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JournalEntryTest {

  private static final Instant NOW = Instant.parse("2026-12-08T03:00:00.123456789Z");
  private static final String HASH_A = "a".repeat(64);
  private static final String HASH_B = "b".repeat(64);

  @Test
  @DisplayName("차변 합과 대변 합이 다르면 전표를 만들 수 없다")
  void rejectsUnbalanced() {
    List<LedgerLine> lines =
        List.of(
            LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.won(10_000)),
            LedgerLine.credit(2, Account.MERCHANT_CONTRIBUTION, Money.won(9_000)));

    assertThatThrownBy(() -> JournalEntry.draft(1L, NOW, lines, null, null))
        .isInstanceOf(UnbalancedJournalEntryException.class);
  }

  @Test
  @DisplayName("0원 분개는 만들 수 없다")
  void rejectsZeroAmount() {
    assertThatThrownBy(() -> LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.ZERO))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThatThrownBy(
            () ->
                JournalEntry.deposit(
                    1L, NOW, Account.MERCHANT_CONTRIBUTION, Money.ZERO, null, null))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("분개가 1개뿐인 전표는 만들 수 없다")
  void rejectsSingleLine() {
    List<LedgerLine> lines = List.of(LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.won(1)));

    assertThatThrownBy(() -> JournalEntry.draft(1L, NOW, lines, null, null))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("분개 번호가 겹치면 거부한다")
  void rejectsDuplicateLineNo() {
    List<LedgerLine> lines =
        List.of(
            LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.won(1)),
            LedgerLine.credit(1, Account.SEOUL_MATCHING, Money.won(1)));

    assertThatThrownBy(() -> JournalEntry.draft(1L, NOW, lines, null, null))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("메모에 줄바꿈이 있으면 거부한다")
  void rejectsNewlineInMemo() {
    assertThatThrownBy(
            () ->
                JournalEntry.deposit(
                    1L, NOW, Account.SEOUL_MATCHING, Money.won(1), "첫 줄\nseq=999", null))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThatThrownBy(
            () ->
                JournalEntry.deposit(1L, NOW, Account.SEOUL_MATCHING, Money.won(1), "a\rb", null))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("증빙 해시는 소문자 hex 64자만 받는다")
  void rejectsInvalidEvidenceHash() {
    assertThatThrownBy(
            () ->
                JournalEntry.deposit(
                    1L, NOW, Account.SEOUL_MATCHING, Money.won(1), null, "A".repeat(64)))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("입금은 수입 계정, 지출은 비용 계정만 받는다")
  void enforcesAccountTypes() {
    assertThatThrownBy(
            () -> JournalEntry.deposit(1L, NOW, Account.CLEANING, Money.won(1), null, null))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThatThrownBy(
            () -> JournalEntry.expense(1L, NOW, Account.SEOUL_MATCHING, Money.won(1), null, null))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("발생 시각은 마이크로초로 잘린다")
  void truncatesToMicros() {
    JournalEntry entry =
        JournalEntry.deposit(1L, NOW, Account.SEOUL_MATCHING, Money.won(1), null, null);

    assertThat(entry.getOccurredAt()).isEqualTo(Instant.parse("2026-12-08T03:00:00.123456Z"));
  }

  @Test
  @DisplayName("역분개 전표는 차대를 뒤집고 원 전표와 합치면 계정별 합계가 0이다")
  void reversalNetsToZero() {
    JournalEntry original =
        JournalEntry.expense(1L, NOW, Account.CLEANING, Money.won(50_000), "청소 용역", null)
            .withChain(7L, HASH_A, HASH_B);

    JournalEntry reversal = original.reverse(NOW.plusSeconds(60), "금액 오기입");

    assertThat(reversal.getReversalOf()).isEqualTo(7L);
    assertThat(reversal.isChained()).isFalse();
    for (Account account : Account.values()) {
      assertThat(original.netDebitOf(account) + reversal.netDebitOf(account)).isZero();
    }
    assertThat(reversal.getLines())
        .extracting(LedgerLine::side)
        .containsExactly(EntrySide.CREDIT, EntrySide.DEBIT);
  }

  @Test
  @DisplayName("체인에 기록되지 않은 전표나 역분개 전표는 역분개할 수 없다")
  void rejectsInvalidReversal() {
    JournalEntry draft =
        JournalEntry.deposit(1L, NOW, Account.SEOUL_MATCHING, Money.won(1), null, null);
    assertThatThrownBy(() -> draft.reverse(NOW, null)).isInstanceOf(InvalidReversalException.class);

    JournalEntry reversal = draft.withChain(1L, HASH_A, HASH_B).reverse(NOW, null);
    JournalEntry chainedReversal = reversal.withChain(2L, HASH_B, HASH_A);
    assertThatThrownBy(() -> chainedReversal.reverse(NOW, null))
        .isInstanceOf(InvalidReversalException.class);
  }

  @Test
  @DisplayName("영수증 번호는 R-{seq}-{해시 앞 8자}다")
  void receiptNumber() {
    JournalEntry entry =
        JournalEntry.deposit(1L, NOW, Account.SEOUL_MATCHING, Money.won(1), null, null)
            .withChain(12L, HASH_A, "0123456789abcdef" + "0".repeat(48));

    assertThat(entry.receiptNumber().value()).isEqualTo("R-12-01234567");
  }
}
