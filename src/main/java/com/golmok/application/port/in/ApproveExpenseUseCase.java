package com.golmok.application.port.in;

import com.golmok.domain.model.ExpenseApprovalRequest;
import com.golmok.domain.model.JournalEntry;

public interface ApproveExpenseUseCase {

  ExpenseApproval approve(long requestId, String approverId);

  ExpenseApprovalRequest reject(long requestId, String approverId, String reason);

  record ExpenseApproval(ExpenseApprovalRequest request, JournalEntry entry) {}
}
