package com.golmok.adapter.out.persistence;

import com.golmok.domain.model.ExpenseApprovalRequest;
import com.golmok.domain.model.Money;
import org.springframework.stereotype.Component;

@Component
public class ExpenseApprovalRequestMapper {

  public ExpenseApprovalRequestJpaEntity toEntity(ExpenseApprovalRequest request) {
    return new ExpenseApprovalRequestJpaEntity(
        request.getId(),
        request.getAlleyId(),
        request.getExpenseAccount(),
        request.getAmount().value(),
        request.getMemo(),
        request.getEvidenceHash(),
        request.getDrafterId(),
        request.getApproverId(),
        request.getStatus(),
        request.getRejectionReason(),
        request.getJournalSeq(),
        request.getRequestedAt(),
        request.getDecidedAt());
  }

  public ExpenseApprovalRequest toDomain(ExpenseApprovalRequestJpaEntity entity) {
    return ExpenseApprovalRequest.reconstruct(
        entity.getId(),
        entity.getAlleyId(),
        entity.getExpenseAccount(),
        Money.won(entity.getAmount()),
        entity.getMemo(),
        entity.getEvidenceHash(),
        entity.getDrafterId(),
        entity.getRequestedAt(),
        entity.getApproverId(),
        entity.getStatus(),
        entity.getRejectionReason(),
        entity.getJournalSeq(),
        entity.getDecidedAt());
  }
}
