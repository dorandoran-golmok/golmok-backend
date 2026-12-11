package com.golmok.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.exception.InvalidApprovalRequestException;
import com.golmok.domain.exception.InvalidApprovalTransitionException;
import com.golmok.domain.exception.InvalidJournalEntryException;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.exception.RejectionReasonRequiredException;
import com.golmok.domain.exception.SelfApprovalNotAllowedException;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ApprovalRequestTest {

  private static final Instant NOW = Instant.parse("2026-12-08T03:00:00.123456789Z");
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
  private static final String HASH_A = "a".repeat(64);
  private static final String HASH_B = "b".repeat(64);

  private ApprovalRequest expense() {
    return ApprovalRequest.expense(
        1L, Account.SOUNDPROOFING, Money.won(300_000), "방음 패널", null, null, "council-01", NOW);
  }

  private JournalEntry chainedDeposit() {
    return JournalEntry.deposit(
            1L, NOW, TODAY, Account.SEOUL_MATCHING, Money.won(10_000), null, null, "council-01")
        .withChain(5L, HASH_A, HASH_B);
  }

  @Test
  @DisplayName("지출 기안의 거래일을 생략하면 기안일(KST), 미래면 거부한다")
  void expenseTransactedOn() {
    Instant kstMorning = Instant.parse("2026-12-07T16:00:00Z");
    ApprovalRequest request =
        ApprovalRequest.expense(1L, Account.CLEANING, Money.won(1), null, null, null, "council-01", kstMorning);

    assertThat(request.getTransactedOn()).isEqualTo(TODAY);
    assertThat(request.getType()).isEqualTo(ApprovalType.EXPENSE);
    assertThatThrownBy(
            () ->
                ApprovalRequest.expense(
                    1L, Account.CLEANING, Money.won(1), null, null, TODAY.plusDays(1), "council-01", kstMorning))
        .isInstanceOf(InvalidJournalEntryException.class);
  }

  @Test
  @DisplayName("기안자가 직접 승인·반려하면 거부한다")
  void rejectsSelfDecision() {
    ApprovalRequest request = expense();

    assertThatThrownBy(() -> request.approveExpense("council-01", NOW))
        .isInstanceOf(SelfApprovalNotAllowedException.class);
    assertThatThrownBy(() -> request.reject("council-01", "중복", NOW))
        .isInstanceOf(SelfApprovalNotAllowedException.class);
    assertThat(request.getStatus()).isEqualTo(ApprovalStatus.PENDING);
  }

  @Test
  @DisplayName("지출 승인은 기안 거래일과 기안자·승인자를 담은 전표를 만든다")
  void approveExpense() {
    ApprovalRequest request =
        ApprovalRequest.expense(
            1L, Account.CLEANING, Money.won(40_000), null, null, LocalDate.of(2026, 12, 1), "council-01", NOW);

    JournalEntry entry = request.approveExpense("council-02", Instant.parse("2026-12-10T01:00:00Z"));

    assertThat(request.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
    assertThat(entry.getTransactedOn()).isEqualTo(LocalDate.of(2026, 12, 1));
    assertThat(entry.getRecordedBy()).isEqualTo("council-01");
    assertThat(entry.getApprovedBy()).isEqualTo("council-02");
    assertThat(entry.netDebitOf(Account.FUND_DEPOSIT)).isEqualTo(-40_000);
  }

  @Test
  @DisplayName("역분개 기안은 대상 전표와 사유가 필요하고, 역분개 전표는 대상이 될 수 없다")
  void reversalDraft() {
    JournalEntry target = chainedDeposit();
    ApprovalRequest request = ApprovalRequest.reversal(target, "금액 오기입", "council-01", NOW);

    assertThat(request.getType()).isEqualTo(ApprovalType.REVERSAL);
    assertThat(request.getTargetSeq()).isEqualTo(5L);
    assertThat(request.getAlleyId()).isEqualTo(1L);
    assertThatThrownBy(() -> ApprovalRequest.reversal(target, " ", "council-01", NOW))
        .isInstanceOf(InvalidReversalException.class);

    JournalEntry reversalEntry =
        target.reverse(NOW, "사유", "council-01", "council-02").withChain(6L, HASH_B, HASH_A);
    assertThatThrownBy(() -> ApprovalRequest.reversal(reversalEntry, "사유", "council-01", NOW))
        .isInstanceOf(InvalidReversalException.class);
  }

  @Test
  @DisplayName("역분개 승인은 승인일을 거래일로, 기안자를 기록자로, 승인자를 승인자로 둔다")
  void approveReversal() {
    JournalEntry target = chainedDeposit();
    ApprovalRequest request = ApprovalRequest.reversal(target, "금액 오기입", "council-02", NOW);

    assertThatThrownBy(() -> request.approveReversal("council-02", NOW, target))
        .isInstanceOf(SelfApprovalNotAllowedException.class);
    assertThatThrownBy(() -> request.approveExpense("council-01", NOW))
        .isInstanceOf(InvalidApprovalTransitionException.class);

    JournalEntry reversal = request.approveReversal("council-01", Instant.parse("2026-12-09T16:00:00Z"), target);

    assertThat(reversal.getReversalOf()).isEqualTo(5L);
    assertThat(reversal.getTransactedOn()).isEqualTo(LocalDate.of(2026, 12, 10));
    assertThat(reversal.getMemo()).isEqualTo("금액 오기입");
    assertThat(reversal.getRecordedBy()).isEqualTo("council-02");
    assertThat(reversal.getApprovedBy()).isEqualTo("council-01");
  }

  @Test
  @DisplayName("결정된 기안은 다시 결정할 수 없고 반려에는 사유가 필요하다")
  void transitions() {
    ApprovalRequest request = expense();
    assertThatThrownBy(() -> request.reject("council-02", " ", NOW))
        .isInstanceOf(RejectionReasonRequiredException.class);

    request.reject("council-02", "견적 재요청", NOW);

    assertThat(request.getStatus()).isEqualTo(ApprovalStatus.REJECTED);
    assertThatThrownBy(() -> request.approveExpense("council3", NOW))
        .isInstanceOf(InvalidApprovalTransitionException.class);
  }

  @Test
  @DisplayName("수입 계정이나 0원으로는 지출 기안을 할 수 없다")
  void validatesExpenseDraft() {
    assertThatThrownBy(
            () ->
                ApprovalRequest.expense(
                    1L, Account.SEOUL_MATCHING, Money.won(1), null, null, null, "council-01", NOW))
        .isInstanceOf(InvalidApprovalRequestException.class);
    assertThatThrownBy(
            () -> ApprovalRequest.expense(1L, Account.CLEANING, Money.ZERO, null, null, null, "council-01", NOW))
        .isInstanceOf(InvalidApprovalRequestException.class);
  }

  @Test
  @DisplayName("기안·결정 시각은 마이크로초로 잘린다")
  void truncatesTimestamps() {
    ApprovalRequest request = expense();
    request.approveExpense("council-02", NOW);

    Instant micros = Instant.parse("2026-12-08T03:00:00.123456Z");
    assertThat(request.getRequestedAt()).isEqualTo(micros);
    assertThat(request.getDecidedAt()).isEqualTo(micros);
  }
}
