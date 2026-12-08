package com.golmok.application.port.out;

import com.golmok.domain.model.ApprovalRequest;
import com.golmok.domain.model.ApprovalStatus;
import com.golmok.domain.model.ApprovalType;
import java.util.Optional;

public interface ApprovalRequestRepositoryPort {

  ApprovalRequest save(ApprovalRequest request);

  Optional<ApprovalRequest> findByIdForUpdate(long id);

  boolean existsPendingReversal(long targetSeq);

  PageResult<ApprovalRequest> findPage(ApprovalStatus status, ApprovalType type, int page, int size);
}
