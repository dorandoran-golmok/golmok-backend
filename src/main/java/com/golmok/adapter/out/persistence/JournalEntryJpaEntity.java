package com.golmok.adapter.out.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "journal_entry")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JournalEntryJpaEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true)
  private Long seq;

  @Column(name = "alley_id", nullable = false)
  private Long alleyId;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Column(length = 200)
  private String memo;

  @Column(name = "evidence_hash", length = 64)
  private String evidenceHash;

  @Column(name = "prev_hash", nullable = false, length = 64)
  private String prevHash;

  @Column(nullable = false, unique = true, length = 64)
  private String hash;

  @Column(name = "reversal_of")
  private Long reversalOf;

  @OneToMany(mappedBy = "entry", cascade = CascadeType.PERSIST)
  @OrderBy("lineNo ASC")
  private List<LedgerLineJpaEntity> lines = new ArrayList<>();

  JournalEntryJpaEntity(
      Long seq,
      Long alleyId,
      Instant occurredAt,
      String memo,
      String evidenceHash,
      String prevHash,
      String hash,
      Long reversalOf) {
    this.seq = seq;
    this.alleyId = alleyId;
    this.occurredAt = occurredAt;
    this.memo = memo;
    this.evidenceHash = evidenceHash;
    this.prevHash = prevHash;
    this.hash = hash;
    this.reversalOf = reversalOf;
  }

  void addLine(LedgerLineJpaEntity line) {
    lines.add(line);
  }
}
