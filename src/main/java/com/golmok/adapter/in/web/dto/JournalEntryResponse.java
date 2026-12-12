package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.JournalEntry;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record JournalEntryResponse(
    long seq,
    String receiptNo,
    long alleyId,
    Instant occurredAt,
    LocalDate transactedOn,
    List<LedgerLineResponse> lines,
    String memo,
    String evidenceHash,
    Long reversalOf,
    ActorsResponse actors,
    String prevHash,
    String hash) {

  public static JournalEntryResponse from(JournalEntry entry, Map<String, String> names) {
    return new JournalEntryResponse(
        entry.getSeq(),
        entry.receiptNumber().value(),
        entry.getAlleyId(),
        entry.getOccurredAt(),
        entry.getTransactedOn(),
        entry.getLines().stream().map(LedgerLineResponse::from).toList(),
        entry.getMemo(),
        entry.getEvidenceHash(),
        entry.getReversalOf(),
        ActorsResponse.from(entry, names),
        entry.getPrevHash(),
        entry.getHash());
  }
}
