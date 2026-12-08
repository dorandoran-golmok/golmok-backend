package com.golmok.adapter.out.persistence;

import com.golmok.domain.model.ApprovalRequest;
import com.golmok.domain.model.Money;
import org.springframework.stereotype.Component;

@Component
public class ApprovalRequestMapper {

  public ApprovalRequestJpaEntity toEntity(ApprovalRequest request) {
    return new ApprovalRequestJpaEntity(
        request.getId(),
        request.getType(),
        request.getAlleyId(),
        request.getExpenseAccount(),
        request.getAmount() == null ? null : request.getAmount().value(),
        request.getMemo(),
        request.getEvidenceHash(),
        request.getTransactedOn(),
        request.getTargetSeq(),
        request.getDrafterId(),
        request.getApproverId(),
        request.getStatus(),
        request.getRejectionReason(),
        request.getJournalSeq(),
        request.getRequestedAt(),
        request.getDecidedAt());
  }

  public ApprovalRequest toDomain(ApprovalRequestJpaEntity entity) {
    return ApprovalRequest.reconstruct(
        entity.getId(),
        entity.getType(),
        entity.getAlleyId(),
        entity.getExpenseAccount(),
        entity.getAmount() == null ? null : Money.won(entity.getAmount()),
        entity.getMemo(),
        entity.getEvidenceHash(),
        entity.getTransactedOn(),
        entity.getTargetSeq(),
        entity.getDrafterId(),
        entity.getRequestedAt(),
        entity.getApproverId(),
        entity.getStatus(),
        entity.getRejectionReason(),
        entity.getJournalSeq(),
        entity.getDecidedAt());
  }
}
