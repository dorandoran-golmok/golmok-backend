package com.golmok.adapter.out.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JournalEntryJpaRepository extends JpaRepository<JournalEntryJpaEntity, Long> {

  @EntityGraph(attributePaths = "lines")
  Optional<JournalEntryJpaEntity> findBySeq(Long seq);

  @EntityGraph(attributePaths = "lines")
  List<JournalEntryJpaEntity> findAllBySeqLessThanEqualOrderBySeqAsc(Long seq);

  Page<JournalEntryJpaEntity> findByAlleyIdAndTransactedOnBetweenOrderBySeqDesc(
      Long alleyId, LocalDate from, LocalDate to, Pageable pageable);

  @Query(
      "select count(e) as entryCount, max(e.transactedOn) as lastTransactedOn "
          + "from JournalEntryJpaEntity e where e.alleyId = :alleyId")
  AlleyEntryStats statsByAlley(@Param("alleyId") Long alleyId);

  boolean existsByReversalOf(Long reversalOf);

  @Query(
      "select l.account as account, l.side as side, sum(l.amount) as total "
          + "from LedgerLineJpaEntity l where l.entry.alleyId = :alleyId "
          + "group by l.account, l.side")
  List<AccountSideSum> sumByAccountAndSide(@Param("alleyId") Long alleyId);

  @Query(
      "select l.account as account, l.side as side, sum(l.amount) as total "
          + "from LedgerLineJpaEntity l where l.entry.alleyId = :alleyId "
          + "and l.entry.transactedOn between :from and :to "
          + "and l.entry.reversalOf is null "
          + "group by l.account, l.side")
  List<AccountSideSum> sumOriginalsByAccountAndSideBetween(
      @Param("alleyId") Long alleyId, @Param("from") LocalDate from, @Param("to") LocalDate to);

  @Query(
      "select l.account as account, l.side as side, sum(l.amount) as total "
          + "from LedgerLineJpaEntity l where l.entry.alleyId = :alleyId "
          + "and l.entry.transactedOn between :from and :to "
          + "and l.entry.reversalOf is not null "
          + "group by l.account, l.side")
  List<AccountSideSum> sumReversalsByAccountAndSideBetween(
      @Param("alleyId") Long alleyId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
