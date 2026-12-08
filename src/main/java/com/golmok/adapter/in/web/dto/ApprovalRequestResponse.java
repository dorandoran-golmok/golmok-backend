package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.ApprovalRequest;
import java.time.Instant;
import java.time.LocalDate;

public record ApprovalRequestResponse(
    long id,
    String type,
    long alleyId,
    String expenseAccount,
    Long amount,
    String memo,
    String evidenceHash,
    LocalDate transactedOn,
    Long targetSeq,
    String status,
    String drafterId,
    String approverId,
    String rejectionReason,
    Long journalSeq,
    Instant requestedAt,
    Instant decidedAt) {

  public static ApprovalRequestResponse from(ApprovalRequest request) {
    return new ApprovalRequestResponse(
        request.getId(),
        request.getType().name(),
        request.getAlleyId(),
        request.getExpenseAccount() == null ? null : request.getExpenseAccount().code(),
        request.getAmount() == null ? null : request.getAmount().value(),
        request.getMemo(),
        request.getEvidenceHash(),
        request.getTransactedOn(),
        request.getTargetSeq(),
        request.getStatus().name(),
        request.getDrafterId(),
        request.getApproverId(),
        request.getRejectionReason(),
        request.getJournalSeq(),
        request.getRequestedAt(),
        request.getDecidedAt());
  }
}
