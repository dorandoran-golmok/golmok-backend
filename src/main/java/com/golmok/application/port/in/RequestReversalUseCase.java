package com.golmok.application.port.in;

import com.golmok.domain.model.ApprovalRequest;

public interface RequestReversalUseCase {

  ApprovalRequest requestReversal(long targetSeq, String reason, String drafterId);
}
