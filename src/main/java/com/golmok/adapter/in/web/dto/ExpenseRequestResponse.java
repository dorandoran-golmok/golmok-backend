package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.ExpenseApprovalRequest;
import java.time.Instant;

public record ExpenseRequestResponse(
    long id,
    long alleyId,
    String expenseAccount,
    long amount,
    String memo,
    String evidenceHash,
    String status,
    String drafterId,
    String approverId,
    String rejectionReason,
    Long journalSeq,
    Instant requestedAt,
    Instant decidedAt) {

  public static ExpenseRequestResponse from(ExpenseApprovalRequest request) {
    return new ExpenseRequestResponse(
        request.getId(),
        request.getAlleyId(),
        request.getExpenseAccount().code(),
        request.getAmount().value(),
        request.getMemo(),
        request.getEvidenceHash(),
        request.getStatus().name(),
        request.getDrafterId(),
        request.getApproverId(),
        request.getRejectionReason(),
        request.getJournalSeq(),
        request.getRequestedAt(),
        request.getDecidedAt());
  }
}
