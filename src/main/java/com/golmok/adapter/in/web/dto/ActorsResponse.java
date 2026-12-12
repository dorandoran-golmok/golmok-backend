package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.JournalEntry;
import java.util.Map;

public record ActorsResponse(CouncilActorResponse recordedBy, CouncilActorResponse approvedBy) {

  public static ActorsResponse from(JournalEntry entry, Map<String, String> names) {
    return new ActorsResponse(actor(entry.getRecordedBy(), names), actor(entry.getApprovedBy(), names));
  }

  private static CouncilActorResponse actor(String code, Map<String, String> names) {
    return code == null ? null : new CouncilActorResponse(code, names.get(code));
  }
}
