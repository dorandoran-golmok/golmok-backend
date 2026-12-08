package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.JournalEntry;

public record ActorsResponse(String recordedBy, String approvedBy) {

  public static ActorsResponse from(JournalEntry entry) {
    return new ActorsResponse(entry.getRecordedBy(), entry.getApprovedBy());
  }
}
