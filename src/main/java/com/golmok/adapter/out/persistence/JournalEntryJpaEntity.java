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
import java.time.LocalDate;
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

  @Column(name = "transacted_on", nullable = false)
  private LocalDate transactedOn;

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

  @Column(name = "recorded_by", nullable = false, length = 50)
  private String recordedBy;

  @Column(name = "approved_by", length = 50)
  private String approvedBy;

  @OneToMany(mappedBy = "entry", cascade = CascadeType.PERSIST)
  @OrderBy("lineNo ASC")
  private List<LedgerLineJpaEntity> lines = new ArrayList<>();

  JournalEntryJpaEntity(
      Long seq,
      Long alleyId,
      Instant occurredAt,
      LocalDate transactedOn,
      String memo,
      String evidenceHash,
      Long reversalOf,
      String recordedBy,
      String approvedBy,
      String prevHash,
      String hash) {
    this.seq = seq;
    this.alleyId = alleyId;
    this.occurredAt = occurredAt;
    this.transactedOn = transactedOn;
    this.memo = memo;
    this.evidenceHash = evidenceHash;
    this.reversalOf = reversalOf;
    this.recordedBy = recordedBy;
    this.approvedBy = approvedBy;
    this.prevHash = prevHash;
    this.hash = hash;
  }

  void addLine(LedgerLineJpaEntity line) {
    lines.add(line);
  }
}
