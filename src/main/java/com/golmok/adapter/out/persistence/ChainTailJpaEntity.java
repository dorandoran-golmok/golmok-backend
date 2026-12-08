package com.golmok.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "chain_tail")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChainTailJpaEntity {

  static final Integer SINGLE_ROW_ID = 1;

  @Id private Integer id;

  @Column(name = "last_seq", nullable = false)
  private Long lastSeq;

  @Column(name = "last_hash", nullable = false, length = 64)
  private String lastHash;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  void advance(Long lastSeq, String lastHash, Instant updatedAt) {
    this.lastSeq = lastSeq;
    this.lastHash = lastHash;
    this.updatedAt = updatedAt;
  }
}
