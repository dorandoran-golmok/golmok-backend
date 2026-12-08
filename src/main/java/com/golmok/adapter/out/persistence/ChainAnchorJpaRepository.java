package com.golmok.adapter.out.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ChainAnchorJpaRepository extends JpaRepository<ChainAnchorJpaEntity, Long> {

  @Modifying
  @Query(
      value =
          "INSERT INTO chain_anchor (anchor_date, last_seq, last_hash, anchored_at) "
              + "VALUES (:anchorDate, :lastSeq, :lastHash, :anchoredAt) "
              + "ON CONFLICT (anchor_date) DO NOTHING",
      nativeQuery = true)
  int insertIfAbsent(
      @Param("anchorDate") LocalDate anchorDate,
      @Param("lastSeq") Long lastSeq,
      @Param("lastHash") String lastHash,
      @Param("anchoredAt") Instant anchoredAt);

  Optional<ChainAnchorJpaEntity> findByAnchorDate(LocalDate anchorDate);

  Page<ChainAnchorJpaEntity> findAllByOrderByAnchorDateDesc(Pageable pageable);
}
