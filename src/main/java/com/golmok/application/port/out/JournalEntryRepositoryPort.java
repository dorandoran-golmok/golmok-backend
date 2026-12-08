package com.golmok.application.port.out;

import com.golmok.domain.model.AccountTotal;
import com.golmok.domain.model.JournalEntry;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface JournalEntryRepositoryPort {

  JournalEntry append(JournalEntry chainedEntry);

  Optional<JournalEntry> findBySeq(long seq);

  List<JournalEntry> findAllUpToSeq(long seq);

  PageResult<JournalEntry> findPageByAlley(
      long alleyId, LocalDate from, LocalDate to, int page, int size);

  boolean existsReversalOf(long seq);

  List<AccountTotal> sumByAccount(long alleyId);

  List<AccountTotal> sumOriginalsByAccount(long alleyId, LocalDate from, LocalDate to);

  List<AccountTotal> sumReversalsByAccount(long alleyId, LocalDate from, LocalDate to);

  EntryStats statsByAlley(long alleyId);

  record EntryStats(long entryCount, LocalDate lastTransactedOn) {}
}
