package com.golmok.adapter.out.persistence;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.EntrySide;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "ledger_line")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LedgerLineJpaEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "journal_entry_id", nullable = false)
  private JournalEntryJpaEntity entry;

  @Column(name = "line_no", nullable = false)
  private Integer lineNo;

  @Enumerated(EnumType.STRING)
  @Column(name = "account_code", nullable = false, length = 50)
  private Account account;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private EntrySide side;

  @Column(nullable = false)
  private Long amount;

  LedgerLineJpaEntity(
      JournalEntryJpaEntity entry, Integer lineNo, Account account, EntrySide side, Long amount) {
    this.entry = entry;
    this.lineNo = lineNo;
    this.account = account;
    this.side = side;
    this.amount = amount;
  }
}
