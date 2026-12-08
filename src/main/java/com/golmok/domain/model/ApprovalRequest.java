package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidApprovalTransitionException;
import com.golmok.domain.exception.InvalidApprovalRequestException;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.exception.RejectionReasonRequiredException;
import com.golmok.domain.exception.SelfApprovalNotAllowedException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class ApprovalRequest {

  private final Long id;
  private final ApprovalType type;
  private final long alleyId;
  private final Account expenseAccount;
  private final Money amount;
  private final String memo;
  private final String evidenceHash;
  private final LocalDate transactedOn;
  private final Long targetSeq;
  private final String drafterId;
  private final Instant requestedAt;
  private String approverId;
  private ApprovalStatus status;
  private String rejectionReason;
  private Long journalSeq;
  private Instant decidedAt;

  private ApprovalRequest(
      Long id,
      ApprovalType type,
      long alleyId,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      LocalDate transactedOn,
      Long targetSeq,
      String drafterId,
      Instant requestedAt,
      String approverId,
      ApprovalStatus status,
      String rejectionReason,
      Long journalSeq,
      Instant decidedAt) {
    this.id = id;
    this.type = type;
    this.alleyId = alleyId;
    this.expenseAccount = expenseAccount;
    this.amount = amount;
    this.memo = memo;
    this.evidenceHash = evidenceHash;
    this.transactedOn = transactedOn;
    this.targetSeq = targetSeq;
    this.drafterId = drafterId;
    this.requestedAt = requestedAt;
    this.approverId = approverId;
    this.status = status;
    this.rejectionReason = rejectionReason;
    this.journalSeq = journalSeq;
    this.decidedAt = decidedAt;
  }

  public static ApprovalRequest expense(
      long alleyId,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      LocalDate transactedOn,
      String drafterId,
      Instant requestedAt) {
    if (alleyId < 1) {
      throw new InvalidApprovalRequestException("골목 ID가 올바르지 않습니다.");
    }
    if (expenseAccount == null || !expenseAccount.isExpense()) {
      throw new InvalidApprovalRequestException("지출 기안은 비용 계정으로만 할 수 있습니다.");
    }
    if (amount == null || !amount.isPositive()) {
      throw new InvalidApprovalRequestException("지출 금액은 0원보다 커야 합니다.");
    }
    Instant now = requireRequestedAt(requestedAt);
    return new ApprovalRequest(
        null,
        ApprovalType.EXPENSE,
        alleyId,
        expenseAccount,
        amount,
        LedgerText.normalizeMemo(memo),
        LedgerText.normalizeEvidenceHash(evidenceHash),
        LedgerCalendar.orToday(transactedOn, now),
        null,
        LedgerText.requireActor(drafterId, "기안자"),
        now,
        null,
        ApprovalStatus.PENDING,
        null,
        null,
        null);
  }

  public static ApprovalRequest reversal(
      JournalEntry target, String reason, String drafterId, Instant requestedAt) {
    if (target == null) {
      throw new InvalidReversalException("역분개 대상 전표가 필요합니다.");
    }
    target.requireReversible();
    if (reason == null || reason.isBlank()) {
      throw new InvalidReversalException("역분개 사유는 필수입니다.");
    }
    Instant now = requireRequestedAt(requestedAt);
    return new ApprovalRequest(
        null,
        ApprovalType.REVERSAL,
        target.getAlleyId(),
        null,
        null,
        LedgerText.normalizeMemo(reason),
        null,
        null,
        target.getSeq(),
        LedgerText.requireActor(drafterId, "기안자"),
        now,
        null,
        ApprovalStatus.PENDING,
        null,
        null,
        null);
  }

  public static ApprovalRequest reconstruct(
      Long id,
      ApprovalType type,
      long alleyId,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      LocalDate transactedOn,
      Long targetSeq,
      String drafterId,
      Instant requestedAt,
      String approverId,
      ApprovalStatus status,
      String rejectionReason,
      Long journalSeq,
      Instant decidedAt) {
    return new ApprovalRequest(
        id,
        type,
        alleyId,
        expenseAccount,
        amount,
        memo,
        evidenceHash,
        transactedOn,
        targetSeq,
        drafterId,
        requestedAt,
        approverId,
        status,
        rejectionReason,
        journalSeq,
        decidedAt);
  }

  public JournalEntry approveExpense(String approverId, Instant decidedAt) {
    requireType(ApprovalType.EXPENSE);
    decide(approverId, ApprovalStatus.APPROVED, decidedAt);
    return JournalEntry.expense(
        alleyId,
        this.decidedAt,
        transactedOn,
        expenseAccount,
        amount,
        memo,
        evidenceHash,
        drafterId,
        approverId);
  }

  public JournalEntry approveReversal(String approverId, Instant decidedAt, JournalEntry target) {
    requireType(ApprovalType.REVERSAL);
    if (target == null || !target.getSeq().equals(targetSeq)) {
      throw new InvalidReversalException("역분개 대상 전표가 기안과 다릅니다.");
    }
    decide(approverId, ApprovalStatus.APPROVED, decidedAt);
    return target.reverse(this.decidedAt, memo, drafterId, approverId);
  }

  public void reject(String approverId, String reason, Instant decidedAt) {
    if (reason == null || reason.isBlank()) {
      throw new RejectionReasonRequiredException("반려 사유는 필수입니다.");
    }
    String normalized = LedgerText.normalizeMemo(reason);
    decide(approverId, ApprovalStatus.REJECTED, decidedAt);
    this.rejectionReason = normalized;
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

  private void decide(String approverId, ApprovalStatus target, Instant decidedAt) {
    if (approverId == null || approverId.isBlank()) {
      throw new InvalidApprovalRequestException("승인자 ID는 필수입니다.");
    }
    if (approverId.equals(drafterId)) {
      throw new SelfApprovalNotAllowedException("기안자는 자신의 기안을 승인하거나 반려할 수 없습니다.");
    }
    if (!status.canTransitionTo(target)) {
      throw new InvalidApprovalTransitionException(
          "기안 상태를 " + status + "에서 " + target + "(으)로 바꿀 수 없습니다.");
    }
    LedgerText.requireActor(approverId, "승인자");
    this.status = target;
    this.approverId = approverId;
    this.decidedAt = requireRequestedAt(decidedAt);
  }

  private void requireType(ApprovalType expected) {
    if (type != expected) {
      throw new InvalidApprovalTransitionException(type + " 기안을 " + expected + " 방식으로 승인할 수 없습니다.");
    }
  }

  private static Instant requireRequestedAt(Instant instant) {
    if (instant == null) {
      throw new InvalidApprovalRequestException("시각은 필수입니다.");
    }
    return instant.truncatedTo(ChronoUnit.MICROS);
  }

  public Long getId() {
    return id;
  }

  public ApprovalType getType() {
    return type;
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

  public LocalDate getTransactedOn() {
    return transactedOn;
  }

  public Long getTargetSeq() {
    return targetSeq;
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
