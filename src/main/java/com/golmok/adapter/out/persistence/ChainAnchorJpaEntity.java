package com.golmok.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "chain_anchor")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChainAnchorJpaEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "anchor_date", nullable = false, unique = true)
  private LocalDate anchorDate;

  @Column(name = "last_seq", nullable = false)
  private Long lastSeq;

  @Column(name = "last_hash", nullable = false, length = 64)
  private String lastHash;

  @Column(name = "anchored_at", nullable = false)
  private Instant anchoredAt;
}
