package com.golmok.application.port.in;

import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.ApprovalRequest;
import com.golmok.domain.model.ApprovalStatus;
import com.golmok.domain.model.ApprovalType;

public interface GetApprovalsUseCase {

  PageResult<ApprovalRequest> getApprovals(
      ApprovalStatus status, ApprovalType type, int page, int size);
}
