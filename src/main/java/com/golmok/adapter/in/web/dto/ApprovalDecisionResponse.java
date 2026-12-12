package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.in.DecideApprovalUseCase.ApprovalDecision;
import java.util.Map;

public record ApprovalDecisionResponse(ApprovalRequestResponse request, JournalEntryResponse entry) {

  public static ApprovalDecisionResponse from(ApprovalDecision decision, Map<String, String> names) {
    return new ApprovalDecisionResponse(
        ApprovalRequestResponse.from(decision.request()),
        JournalEntryResponse.from(decision.entry(), names));
  }
}
