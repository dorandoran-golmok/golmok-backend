package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.AccountTotal;
import com.golmok.domain.model.EntrySide;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class JournalEntryPersistenceAdapter implements JournalEntryRepositoryPort {

  private final JournalEntryJpaRepository journalEntryJpaRepository;
  private final JournalEntryMapper journalEntryMapper;

  @Override
  public JournalEntry append(JournalEntry chainedEntry) {
    JournalEntryJpaEntity saved = journalEntryJpaRepository.save(journalEntryMapper.toEntity(chainedEntry));
    return journalEntryMapper.toDomain(saved);
  }

  @Override
  public Optional<JournalEntry> findBySeq(long seq) {
    return journalEntryJpaRepository.findBySeq(seq).map(journalEntryMapper::toDomain);
  }

  @Override
  public List<JournalEntry> findAllUpToSeq(long seq) {
    return journalEntryJpaRepository.findAllBySeqLessThanEqualOrderBySeqAsc(seq).stream()
        .map(journalEntryMapper::toDomain)
        .toList();
  }

  @Override
  public PageResult<JournalEntry> findPageByAlley(
      long alleyId, LocalDate from, LocalDate to, int page, int size) {
    Page<JournalEntryJpaEntity> result =
        journalEntryJpaRepository.findByAlleyIdAndTransactedOnBetweenOrderBySeqDesc(
            alleyId, from, to, PageRequest.of(page, size));
    return new PageResult<>(
        result.getContent().stream().map(journalEntryMapper::toDomain).toList(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  public boolean existsReversalOf(long seq) {
    return journalEntryJpaRepository.existsByReversalOf(seq);
  }

  @Override
  public EntryStats statsByAlley(long alleyId) {
    AlleyEntryStats stats = journalEntryJpaRepository.statsByAlley(alleyId);
    return new EntryStats(
        stats.getEntryCount() == null ? 0L : stats.getEntryCount(), stats.getLastTransactedOn());
  }

  @Override
  public List<AccountTotal> sumByAccount(long alleyId) {
    return toTotals(journalEntryJpaRepository.sumByAccountAndSide(alleyId));
  }

  @Override
  public List<AccountTotal> sumOriginalsByAccount(long alleyId, LocalDate from, LocalDate to) {
    return toTotals(
        journalEntryJpaRepository.sumOriginalsByAccountAndSideBetween(alleyId, from, to));
  }

  @Override
  public List<AccountTotal> sumReversalsByAccount(long alleyId, LocalDate from, LocalDate to) {
    return toTotals(
        journalEntryJpaRepository.sumReversalsByAccountAndSideBetween(alleyId, from, to));
  }

  private List<AccountTotal> toTotals(List<AccountSideSum> rows) {
    Map<Account, long[]> sums = new EnumMap<>(Account.class);
    for (Account account : Account.values()) {
      sums.put(account, new long[2]);
    }
    for (AccountSideSum row : rows) {
      int index = row.getSide() == EntrySide.DEBIT ? 0 : 1;
      sums.get(row.getAccount())[index] = row.getTotal();
    }
    List<AccountTotal> totals = new ArrayList<>();
    sums.forEach(
        (account, values) ->
            totals.add(new AccountTotal(account, Money.won(values[0]), Money.won(values[1]))));
    return totals;
  }
}
