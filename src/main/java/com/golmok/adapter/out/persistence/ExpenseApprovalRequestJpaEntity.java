package com.golmok.adapter.out.persistence;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.ApprovalStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "expense_approval_request")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExpenseApprovalRequestJpaEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "alley_id", nullable = false)
  private Long alleyId;

  @Enumerated(EnumType.STRING)
  @Column(name = "expense_account", nullable = false, length = 50)
  private Account expenseAccount;

  @Column(nullable = false)
  private Long amount;

  @Column(length = 200)
  private String memo;

  @Column(name = "evidence_hash", length = 64)
  private String evidenceHash;

  @Column(name = "drafter_id", nullable = false, length = 50)
  private String drafterId;

  @Column(name = "approver_id", length = 50)
  private String approverId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private ApprovalStatus status;

  @Column(name = "rejection_reason", length = 200)
  private String rejectionReason;

  @Column(name = "journal_seq")
  private Long journalSeq;

  @Column(name = "requested_at", nullable = false)
  private Instant requestedAt;

  @Column(name = "decided_at")
  private Instant decidedAt;

  ExpenseApprovalRequestJpaEntity(
      Long id,
      Long alleyId,
      Account expenseAccount,
      Long amount,
      String memo,
      String evidenceHash,
      String drafterId,
      String approverId,
      ApprovalStatus status,
      String rejectionReason,
      Long journalSeq,
      Instant requestedAt,
      Instant decidedAt) {
    this.id = id;
    this.alleyId = alleyId;
    this.expenseAccount = expenseAccount;
    this.amount = amount;
    this.memo = memo;
    this.evidenceHash = evidenceHash;
    this.drafterId = drafterId;
    this.approverId = approverId;
    this.status = status;
    this.rejectionReason = rejectionReason;
    this.journalSeq = journalSeq;
    this.requestedAt = requestedAt;
    this.decidedAt = decidedAt;
  }
}
