package com.golmok.application.port.in;

import com.golmok.domain.model.ApprovalRequest;
import com.golmok.domain.model.JournalEntry;

public interface DecideApprovalUseCase {

  ApprovalDecision approve(long requestId, String approverId);

  ApprovalRequest reject(long requestId, String approverId, String reason);

  record ApprovalDecision(ApprovalRequest request, JournalEntry entry) {}
}
