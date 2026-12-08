package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.ExpenseApprovalRepositoryPort;
import com.golmok.domain.model.ExpenseApprovalRequest;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ExpenseApprovalPersistenceAdapter implements ExpenseApprovalRepositoryPort {

  private final ExpenseApprovalRequestJpaRepository expenseApprovalRequestJpaRepository;
  private final ExpenseApprovalRequestMapper expenseApprovalRequestMapper;

  @Override
  public ExpenseApprovalRequest save(ExpenseApprovalRequest request) {
    ExpenseApprovalRequestJpaEntity saved =
        expenseApprovalRequestJpaRepository.save(expenseApprovalRequestMapper.toEntity(request));
    return expenseApprovalRequestMapper.toDomain(saved);
  }

  @Override
  public Optional<ExpenseApprovalRequest> findByIdForUpdate(long id) {
    return expenseApprovalRequestJpaRepository
        .findByIdForUpdate(id)
        .map(expenseApprovalRequestMapper::toDomain);
  }
}
