package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidApprovalTransitionException;
import com.golmok.domain.exception.InvalidExpenseRequestException;
import com.golmok.domain.exception.RejectionReasonRequiredException;
import com.golmok.domain.exception.SelfApprovalNotAllowedException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class ExpenseApprovalRequest {

  private final Long id;
  private final long alleyId;
  private final Account expenseAccount;
  private final Money amount;
  private final String memo;
  private final String evidenceHash;
  private final String drafterId;
  private final Instant requestedAt;
  private String approverId;
  private ApprovalStatus status;
  private String rejectionReason;
  private Long journalSeq;
  private Instant decidedAt;

  private ExpenseApprovalRequest(
      Long id,
      long alleyId,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      String drafterId,
      Instant requestedAt,
      String approverId,
      ApprovalStatus status,
      String rejectionReason,
      Long journalSeq,
      Instant decidedAt) {
    this.id = id;
    this.alleyId = alleyId;
    this.expenseAccount = expenseAccount;
    this.amount = amount;
    this.memo = memo;
    this.evidenceHash = evidenceHash;
    this.drafterId = drafterId;
    this.requestedAt = requestedAt;
    this.approverId = approverId;
    this.status = status;
    this.rejectionReason = rejectionReason;
    this.journalSeq = journalSeq;
    this.decidedAt = decidedAt;
  }

  public static ExpenseApprovalRequest draft(
      long alleyId,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      String drafterId,
      Instant requestedAt) {
    if (alleyId < 1) {
      throw new InvalidExpenseRequestException("골목 ID가 올바르지 않습니다.");
    }
    if (expenseAccount == null || !expenseAccount.isExpense()) {
      throw new InvalidExpenseRequestException("지출 기안은 비용 계정으로만 할 수 있습니다.");
    }
    if (amount == null || !amount.isPositive()) {
      throw new InvalidExpenseRequestException("지출 금액은 0원보다 커야 합니다.");
    }
    if (drafterId == null || drafterId.isBlank()) {
      throw new InvalidExpenseRequestException("기안자 ID는 필수입니다.");
    }
    if (requestedAt == null) {
      throw new InvalidExpenseRequestException("기안 시각은 필수입니다.");
    }
    return new ExpenseApprovalRequest(
        null,
        alleyId,
        expenseAccount,
        amount,
        LedgerText.normalizeMemo(memo),
        LedgerText.normalizeEvidenceHash(evidenceHash),
        drafterId,
        requestedAt.truncatedTo(ChronoUnit.MICROS),
        null,
        ApprovalStatus.PENDING,
        null,
        null,
        null);
  }

  public static ExpenseApprovalRequest reconstruct(
      Long id,
      long alleyId,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      String drafterId,
      Instant requestedAt,
      String approverId,
      ApprovalStatus status,
      String rejectionReason,
      Long journalSeq,
      Instant decidedAt) {
    return new ExpenseApprovalRequest(
        id,
        alleyId,
        expenseAccount,
        amount,
        memo,
        evidenceHash,
        drafterId,
        requestedAt,
        approverId,
        status,
        rejectionReason,
        journalSeq,
        decidedAt);
  }

  public JournalEntry approve(String approverId, Instant decidedAt) {
    requireApprover(approverId);
    transitionTo(ApprovalStatus.APPROVED);
    this.approverId = approverId;
    this.decidedAt = decidedAt.truncatedTo(ChronoUnit.MICROS);
    return JournalEntry.expense(alleyId, decidedAt, expenseAccount, amount, memo, evidenceHash);
  }

  public void reject(String approverId, String reason, Instant decidedAt) {
    requireApprover(approverId);
    if (reason == null || reason.isBlank()) {
      throw new RejectionReasonRequiredException("반려 사유는 필수입니다.");
    }
    transitionTo(ApprovalStatus.REJECTED);
    this.approverId = approverId;
    this.rejectionReason = LedgerText.normalizeMemo(reason);
    this.decidedAt = decidedAt.truncatedTo(ChronoUnit.MICROS);
  }

  public void linkJournal(long seq) {
    if (status != ApprovalStatus.APPROVED) {
      throw new InvalidApprovalTransitionException("승인된 기안만 전표와 연결할 수 있습니다.");
    }
    if (journalSeq != null) {
      throw new InvalidApprovalTransitionException("이미 전표와 연결된 기안입니다.");
    }
    this.journalSeq = seq;
  }

  private void requireApprover(String approverId) {
    if (approverId == null || approverId.isBlank()) {
      throw new InvalidExpenseRequestException("승인자 ID는 필수입니다.");
    }
    if (approverId.equals(drafterId)) {
      throw new SelfApprovalNotAllowedException("기안자는 자신의 기안을 승인하거나 반려할 수 없습니다.");
    }
  }

  private void transitionTo(ApprovalStatus target) {
    if (!status.canTransitionTo(target)) {
      throw new InvalidApprovalTransitionException(
          "기안 상태를 " + status + "에서 " + target + "(으)로 바꿀 수 없습니다.");
    }
    this.status = target;
  }

  public Long getId() {
    return id;
  }

  public long getAlleyId() {
    return alleyId;
  }

  public Account getExpenseAccount() {
    return expenseAccount;
  }

  public Money getAmount() {
    return amount;
  }

  public String getMemo() {
    return memo;
  }

  public String getEvidenceHash() {
    return evidenceHash;
  }

  public String getDrafterId() {
    return drafterId;
  }

  public Instant getRequestedAt() {
    return requestedAt;
  }

  public String getApproverId() {
    return approverId;
  }

  public ApprovalStatus getStatus() {
    return status;
  }

  public String getRejectionReason() {
    return rejectionReason;
  }

  public Long getJournalSeq() {
    return journalSeq;
  }

  public Instant getDecidedAt() {
    return decidedAt;
  }
}
