package com.golmok.adapter.out.persistence;

import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.LedgerLine;
import com.golmok.domain.model.Money;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class JournalEntryMapper {

  public JournalEntryJpaEntity toEntity(JournalEntry entry) {
    JournalEntryJpaEntity entity =
        new JournalEntryJpaEntity(
            entry.getSeq(),
            entry.getAlleyId(),
            entry.getOccurredAt(),
            entry.getTransactedOn(),
            entry.getMemo(),
            entry.getEvidenceHash(),
            entry.getReversalOf(),
            entry.getRecordedBy(),
            entry.getApprovedBy(),
            entry.getPrevHash(),
            entry.getHash());
    for (LedgerLine line : entry.getLines()) {
      entity.addLine(
          new LedgerLineJpaEntity(
              entity, line.lineNo(), line.account(), line.side(), line.amount().value()));
    }
    return entity;
  }

  public JournalEntry toDomain(JournalEntryJpaEntity entity) {
    List<LedgerLine> lines =
        entity.getLines().stream()
            .map(
                line ->
                    new LedgerLine(
                        line.getLineNo(), line.getAccount(), line.getSide(), Money.won(line.getAmount())))
            .toList();
    return JournalEntry.reconstruct(
        entity.getSeq(),
        entity.getAlleyId(),
        entity.getOccurredAt(),
        entity.getTransactedOn(),
        lines,
        entity.getMemo(),
        entity.getEvidenceHash(),
        entity.getReversalOf(),
        entity.getRecordedBy(),
        entity.getApprovedBy(),
        entity.getPrevHash(),
        entity.getHash());
  }
}
