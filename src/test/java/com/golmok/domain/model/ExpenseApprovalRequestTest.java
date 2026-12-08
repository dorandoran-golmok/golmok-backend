package com.golmok.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.exception.InvalidApprovalTransitionException;
import com.golmok.domain.exception.InvalidExpenseRequestException;
import com.golmok.domain.exception.RejectionReasonRequiredException;
import com.golmok.domain.exception.SelfApprovalNotAllowedException;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExpenseApprovalRequestTest {

  private static final Instant NOW = Instant.parse("2026-12-08T03:00:00Z");

  private ExpenseApprovalRequest pending() {
    return ExpenseApprovalRequest.draft(
        1L, Account.SOUNDPROOFING, Money.won(300_000), "방음 패널", null, "council1", NOW);
  }

  @Test
  @DisplayName("기안자가 직접 승인하면 거부한다")
  void rejectsSelfApproval() {
    ExpenseApprovalRequest request = pending();

    assertThatThrownBy(() -> request.approve("council1", NOW))
        .isInstanceOf(SelfApprovalNotAllowedException.class);
    assertThat(request.getStatus()).isEqualTo(ApprovalStatus.PENDING);
  }

  @Test
  @DisplayName("기안자가 직접 반려해도 거부한다")
  void rejectsSelfRejection() {
    assertThatThrownBy(() -> pending().reject("council1", "중복", NOW))
        .isInstanceOf(SelfApprovalNotAllowedException.class);
  }

  @Test
  @DisplayName("다른 담당자가 승인하면 지출 전표가 만들어진다")
  void approveCreatesExpenseEntry() {
    ExpenseApprovalRequest request = pending();

    JournalEntry entry = request.approve("council2", NOW);

    assertThat(request.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
    assertThat(request.getApproverId()).isEqualTo("council2");
    assertThat(entry.netDebitOf(Account.SOUNDPROOFING)).isEqualTo(300_000);
    assertThat(entry.netDebitOf(Account.FUND_DEPOSIT)).isEqualTo(-300_000);
  }

  @Test
  @DisplayName("결정된 기안은 다시 승인하거나 반려할 수 없다")
  void rejectsSecondDecision() {
    ExpenseApprovalRequest request = pending();
    request.approve("council2", NOW);

    assertThatThrownBy(() -> request.approve("council3", NOW))
        .isInstanceOf(InvalidApprovalTransitionException.class);
    assertThatThrownBy(() -> request.reject("council3", "취소", NOW))
        .isInstanceOf(InvalidApprovalTransitionException.class);
  }

  @Test
  @DisplayName("기안·결정 시각은 DB 정밀도에 맞춰 마이크로초로 잘린다")
  void truncatesTimestampsToMicros() {
    Instant nanos = Instant.parse("2026-12-08T03:00:00.123456789Z");
    ExpenseApprovalRequest request =
        ExpenseApprovalRequest.draft(
            1L, Account.CLEANING, Money.won(1), null, null, "council1", nanos);

    JournalEntry entry = request.approve("council2", nanos);

    Instant micros = Instant.parse("2026-12-08T03:00:00.123456Z");
    assertThat(request.getRequestedAt()).isEqualTo(micros);
    assertThat(request.getDecidedAt()).isEqualTo(micros);
    assertThat(entry.getOccurredAt()).isEqualTo(micros);
  }

  @Test
  @DisplayName("반려 사유가 없으면 거부한다")
  void requiresRejectionReason() {
    assertThatThrownBy(() -> pending().reject("council2", " ", NOW))
        .isInstanceOf(RejectionReasonRequiredException.class);
  }

  @Test
  @DisplayName("수입 계정이나 0원으로는 기안할 수 없다")
  void validatesDraft() {
    assertThatThrownBy(
            () ->
                ExpenseApprovalRequest.draft(
                    1L, Account.SEOUL_MATCHING, Money.won(1), null, null, "council1", NOW))
        .isInstanceOf(InvalidExpenseRequestException.class);
    assertThatThrownBy(
            () ->
                ExpenseApprovalRequest.draft(
                    1L, Account.CLEANING, Money.ZERO, null, null, "council1", NOW))
        .isInstanceOf(InvalidExpenseRequestException.class);
  }
}
