package com.golmok.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.exception.InvalidJournalEntryException;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.exception.UnbalancedJournalEntryException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JournalEntryTest {

  private static final Instant NOW = Instant.parse("2026-12-08T03:00:00.123456789Z");
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
  private static final String HASH_A = "a".repeat(64);
  private static final String HASH_B = "b".repeat(64);

  private static JournalEntry deposit(long amount) {
    return JournalEntry.deposit(
        1L, NOW, TODAY, Account.SEOUL_MATCHING, Money.won(amount), null, null, "council-01");
  }

  @Test
  @DisplayName("차변 합과 대변 합이 다르면 전표를 만들 수 없다")
  void rejectsUnbalanced() {
    List<LedgerLine> lines =
        List.of(
            LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.won(10_000)),
            LedgerLine.credit(2, Account.MERCHANT_CONTRIBUTION, Money.won(9_000)));

    assertThatThrownBy(() -> JournalEntry.draft(1L, NOW, TODAY, lines, null, null, "council-01", null))
        .isInstanceOf(UnbalancedJournalEntryException.class);
  }

  @Test
  @DisplayName("0원 분개는 만들 수 없다")
  void rejectsZeroAmount() {
    assertThatThrownBy(() -> LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.ZERO))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThatThrownBy(() -> deposit(0)).isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("분개가 1개뿐이거나 분개 번호가 겹치면 거부한다")
  void rejectsInvalidLines() {
    List<LedgerLine> single = List.of(LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.won(1)));
    List<LedgerLine> duplicated =
        List.of(
            LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.won(1)),
            LedgerLine.credit(1, Account.SEOUL_MATCHING, Money.won(1)));

    assertThatThrownBy(() -> JournalEntry.draft(1L, NOW, TODAY, single, null, null, "council-01", null))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThatThrownBy(
            () -> JournalEntry.draft(1L, NOW, TODAY, duplicated, null, null, "council-01", null))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("메모 줄바꿈과 대문자 증빙 해시를 거부한다")
  void rejectsInvalidText() {
    assertThatThrownBy(
            () ->
                JournalEntry.deposit(
                    1L, NOW, TODAY, Account.SEOUL_MATCHING, Money.won(1), "첫 줄\nseq=9", null, "council-01"))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThatThrownBy(
            () ->
                JournalEntry.deposit(
                    1L, NOW, TODAY, Account.SEOUL_MATCHING, Money.won(1), null, "A".repeat(64), "council-01"))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("기록자·승인자에 줄바꿈이나 '|'가 있으면 거부한다")
  void rejectsInvalidActors() {
    for (String actor : List.of("", "a|b", "a\nb", "a\rb", "x".repeat(51))) {
      assertThatThrownBy(
              () ->
                  JournalEntry.deposit(
                      1L, NOW, TODAY, Account.SEOUL_MATCHING, Money.won(1), null, null, actor))
          .isInstanceOf(InvalidJournalEntryException.class);
      assertThatThrownBy(
              () ->
                  JournalEntry.expense(
                      1L, NOW, TODAY, Account.CLEANING, Money.won(1), null, null, "council-01", actor))
          .isInstanceOf(InvalidJournalEntryException.class);
    }
  }

  @Test
  @DisplayName("지출은 승인자가 있어야 하고 기록자와 승인자가 달라야 한다")
  void expenseNeedsDifferentApprover() {
    assertThatThrownBy(
            () ->
                JournalEntry.expense(
                    1L, NOW, TODAY, Account.CLEANING, Money.won(1), null, null, "council-01", null))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThatThrownBy(
            () ->
                JournalEntry.expense(
                    1L, NOW, TODAY, Account.CLEANING, Money.won(1), null, null, "council-01", "council-01"))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("입금은 수입 계정, 지출은 비용 계정만 받는다")
  void enforcesAccountTypes() {
    assertThatThrownBy(
            () ->
                JournalEntry.deposit(
                    1L, NOW, TODAY, Account.CLEANING, Money.won(1), null, null, "council-01"))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThatThrownBy(
            () ->
                JournalEntry.expense(
                    1L, NOW, TODAY, Account.SEOUL_MATCHING, Money.won(1), null, null, "council-01", "council-02"))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("거래일은 기록 시각의 KST 날짜보다 미래일 수 없고 과거는 허용한다")
  void transactedOnNotInFuture() {
    Instant kstMidnight = Instant.parse("2026-12-07T15:00:00Z");

    assertThat(
            JournalEntry.deposit(
                    1L, kstMidnight, TODAY, Account.SEOUL_MATCHING, Money.won(1), null, null, "council-01")
                .getTransactedOn())
        .isEqualTo(TODAY);
    assertThatThrownBy(
            () ->
                JournalEntry.deposit(
                    1L, kstMidnight.minusNanos(1000), TODAY, Account.SEOUL_MATCHING, Money.won(1), null, null, "council-01"))
        .isInstanceOf(InvalidJournalEntryException.class);
    assertThat(
            JournalEntry.deposit(
                    1L, NOW, LocalDate.of(2026, 8, 1), Account.SEOUL_MATCHING, Money.won(1), null, null, "council-01")
                .getTransactedOn())
        .isEqualTo(LocalDate.of(2026, 8, 1));
  }

  @Test
  @DisplayName("발생 시각은 마이크로초로 잘린다")
  void truncatesToMicros() {
    assertThat(deposit(1).getOccurredAt()).isEqualTo(Instant.parse("2026-12-08T03:00:00.123456Z"));
  }

  @Test
  @DisplayName("역분개 전표는 차대를 뒤집고 원 전표와 합치면 계정별 합계가 0이다")
  void reversalNetsToZero() {
    JournalEntry original =
        JournalEntry.expense(
                1L, NOW, TODAY, Account.CLEANING, Money.won(50_000), "청소 용역", null, "council-01", "council-02")
            .withChain(7L, HASH_A, HASH_B);

    Instant later = Instant.parse("2026-12-09T01:00:00Z");
    JournalEntry reversal = original.reverse(later, "금액 오기입", "council-02", "council-01");

    assertThat(reversal.getReversalOf()).isEqualTo(7L);
    assertThat(reversal.getTransactedOn()).isEqualTo(LocalDate.of(2026, 12, 9));
    assertThat(reversal.getRecordedBy()).isEqualTo("council-02");
    assertThat(reversal.getApprovedBy()).isEqualTo("council-01");
    for (Account account : Account.values()) {
      assertThat(original.netDebitOf(account) + reversal.netDebitOf(account)).isZero();
    }
    assertThat(reversal.getLines())
        .extracting(LedgerLine::side)
        .containsExactly(EntrySide.CREDIT, EntrySide.DEBIT);
  }

  @Test
  @DisplayName("체인에 없는 전표, 역분개 전표, 사유 없는 역분개는 거부한다")
  void rejectsInvalidReversal() {
    JournalEntry draft = deposit(1);
    assertThatThrownBy(() -> draft.reverse(NOW, "사유", "council-01", "council-02"))
        .isInstanceOf(InvalidReversalException.class);

    JournalEntry chained = draft.withChain(1L, HASH_A, HASH_B);
    assertThatThrownBy(() -> chained.reverse(NOW, " ", "council-01", "council-02"))
        .isInstanceOf(InvalidReversalException.class);

    JournalEntry reversal =
        chained.reverse(NOW, "사유", "council-01", "council-02").withChain(2L, HASH_B, HASH_A);
    assertThatThrownBy(() -> reversal.reverse(NOW, "사유", "council-01", "council-02"))
        .isInstanceOf(InvalidReversalException.class);
  }

  @Test
  @DisplayName("DB에서 읽은 전표는 차대가 맞지 않아도 해시 검증을 위해 읽힌다")
  void reconstructIsLenient() {
    JournalEntry tampered =
        JournalEntry.reconstruct(
            1L,
            1L,
            NOW,
            TODAY.plusDays(10),
            List.of(
                LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.won(2)),
                LedgerLine.credit(2, Account.SEOUL_MATCHING, Money.won(1))),
            null,
            null,
            null,
            "council-01",
            "council-01",
            HASH_A,
            HASH_B);

    assertThat(tampered.getSeq()).isEqualTo(1L);
  }

  @Test
  @DisplayName("영수증 번호는 R-{seq}-{해시 앞 8자}다")
  void receiptNumber() {
    JournalEntry entry = deposit(1).withChain(12L, HASH_A, "0123456789abcdef" + "0".repeat(48));

    assertThat(entry.receiptNumber().value()).isEqualTo("R-12-01234567");
  }
}
