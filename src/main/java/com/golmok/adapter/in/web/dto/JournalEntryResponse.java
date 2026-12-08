package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.JournalEntry;
import java.time.Instant;
import java.util.List;

public record JournalEntryResponse(
    long seq,
    String receiptNo,
    long alleyId,
    Instant occurredAt,
    List<LedgerLineResponse> lines,
    String memo,
    String evidenceHash,
    Long reversalOf,
    String prevHash,
    String hash) {

  public static JournalEntryResponse from(JournalEntry entry) {
    return new JournalEntryResponse(
        entry.getSeq(),
        entry.receiptNumber().value(),
        entry.getAlleyId(),
        entry.getOccurredAt(),
        entry.getLines().stream().map(LedgerLineResponse::from).toList(),
        entry.getMemo(),
        entry.getEvidenceHash(),
        entry.getReversalOf(),
        entry.getPrevHash(),
        entry.getHash());
  }
}
