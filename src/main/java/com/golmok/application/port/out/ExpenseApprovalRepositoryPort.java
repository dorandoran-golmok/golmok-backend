package com.golmok.application.port.out;

import com.golmok.domain.model.ExpenseApprovalRequest;
import java.util.Optional;

public interface ExpenseApprovalRepositoryPort {

  ExpenseApprovalRequest save(ExpenseApprovalRequest request);

  Optional<ExpenseApprovalRequest> findByIdForUpdate(long id);
}
