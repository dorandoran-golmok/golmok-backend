package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidJournalEntryException;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.exception.UnbalancedJournalEntryException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class JournalEntry {

  private static final int MIN_LINES = 2;

  private final Long seq;
  private final long alleyId;
  private final Instant occurredAt;
  private final LocalDate transactedOn;
  private final List<LedgerLine> lines;
  private final String memo;
  private final String evidenceHash;
  private final Long reversalOf;
  private final String recordedBy;
  private final String approvedBy;
  private final String prevHash;
  private final String hash;

  private JournalEntry(
      Long seq,
      long alleyId,
      Instant occurredAt,
      LocalDate transactedOn,
      List<LedgerLine> lines,
      String memo,
      String evidenceHash,
      Long reversalOf,
      String recordedBy,
      String approvedBy,
      String prevHash,
      String hash,
      boolean strict) {
    if (alleyId < 1) {
      throw new InvalidJournalEntryException("골목 ID가 올바르지 않습니다.");
    }
    if (occurredAt == null) {
      throw new InvalidJournalEntryException("기록 시각은 필수입니다.");
    }
    if (reversalOf != null && reversalOf < 1) {
      throw new InvalidJournalEntryException("역분개 대상 순번이 올바르지 않습니다.");
    }
    if (transactedOn == null || recordedBy == null || lines == null || lines.isEmpty()) {
      throw new InvalidJournalEntryException("거래일, 기록자, 분개는 필수입니다.");
    }
    this.seq = seq;
    this.alleyId = alleyId;
    this.occurredAt = occurredAt.truncatedTo(ChronoUnit.MICROS);
    this.reversalOf = reversalOf;
    if (strict) {
      this.transactedOn = LedgerCalendar.requireNotFuture(transactedOn, this.occurredAt);
      this.lines = validateLines(lines);
      this.memo = LedgerText.normalizeMemo(memo);
      this.evidenceHash = LedgerText.normalizeEvidenceHash(evidenceHash);
      this.recordedBy = LedgerText.requireActor(recordedBy, "기록자");
      this.approvedBy = approvedBy == null ? null : LedgerText.requireActor(approvedBy, "승인자");
      if (recordedBy.equals(approvedBy)) {
        throw new InvalidJournalEntryException("기록자와 승인자는 같을 수 없습니다.");
      }
      if (reversalOf != null && approvedBy == null) {
        throw new InvalidJournalEntryException("역분개 전표에는 승인자가 있어야 합니다.");
      }
    } else {
      this.transactedOn = transactedOn;
      this.lines = lines.stream().sorted(Comparator.comparingInt(LedgerLine::lineNo)).toList();
      this.memo = memo;
      this.evidenceHash = evidenceHash;
      this.recordedBy = recordedBy;
      this.approvedBy = approvedBy;
    }
    validateChain(seq, prevHash, hash);
    this.prevHash = prevHash;
    this.hash = hash;
  }

  public static JournalEntry draft(
      long alleyId,
      Instant occurredAt,
      LocalDate transactedOn,
      List<LedgerLine> lines,
      String memo,
      String evidenceHash,
      String recordedBy,
      String approvedBy) {
    return new JournalEntry(
        null,
        alleyId,
        occurredAt,
        transactedOn,
        lines,
        memo,
        evidenceHash,
        null,
        recordedBy,
        approvedBy,
        null,
        null,
        true);
  }

  public static JournalEntry deposit(
      long alleyId,
      Instant occurredAt,
      LocalDate transactedOn,
      Account revenueAccount,
      Money amount,
      String memo,
      String evidenceHash,
      String recordedBy) {
    if (revenueAccount == null || !revenueAccount.isRevenue()) {
      throw new InvalidJournalEntryException("입금은 수입 계정으로만 기록할 수 있습니다.");
    }
    return draft(
        alleyId,
        occurredAt,
        transactedOn,
        List.of(
            LedgerLine.debit(1, Account.FUND_DEPOSIT, amount),
            LedgerLine.credit(2, revenueAccount, amount)),
        memo,
        evidenceHash,
        recordedBy,
        null);
  }

  public static JournalEntry expense(
      long alleyId,
      Instant occurredAt,
      LocalDate transactedOn,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      String recordedBy,
      String approvedBy) {
    if (expenseAccount == null || !expenseAccount.isExpense()) {
      throw new InvalidJournalEntryException("지출은 비용 계정으로만 기록할 수 있습니다.");
    }
    if (approvedBy == null) {
      throw new InvalidJournalEntryException("지출 전표에는 승인자가 있어야 합니다.");
    }
    return draft(
        alleyId,
        occurredAt,
        transactedOn,
        List.of(
            LedgerLine.debit(1, expenseAccount, amount),
            LedgerLine.credit(2, Account.FUND_DEPOSIT, amount)),
        memo,
        evidenceHash,
        recordedBy,
        approvedBy);
  }

  public static JournalEntry reconstruct(
      long seq,
      long alleyId,
      Instant occurredAt,
      LocalDate transactedOn,
      List<LedgerLine> lines,
      String memo,
      String evidenceHash,
      Long reversalOf,
      String recordedBy,
      String approvedBy,
      String prevHash,
      String hash) {
    return new JournalEntry(
        seq,
        alleyId,
        occurredAt,
        transactedOn,
        lines,
        memo,
        evidenceHash,
        reversalOf,
        recordedBy,
        approvedBy,
        prevHash,
        hash,
        false);
  }

  public JournalEntry reverse(Instant occurredAt, String reason, String recordedBy, String approvedBy) {
    requireReversible();
    if (reason == null || reason.isBlank()) {
      throw new InvalidReversalException("역분개 사유는 필수입니다.");
    }
    List<LedgerLine> flipped = lines.stream().map(LedgerLine::flipped).toList();
    return new JournalEntry(
        null,
        alleyId,
        occurredAt,
        LedgerCalendar.dateOf(occurredAt),
        flipped,
        reason,
        null,
        seq,
        recordedBy,
        approvedBy,
        null,
        null,
        true);
  }

  public void requireReversible() {
    if (!isChained()) {
      throw new InvalidReversalException("체인에 기록된 전표만 역분개할 수 있습니다.");
    }
    if (isReversal()) {
      throw new InvalidReversalException("역분개 전표는 다시 역분개할 수 없습니다.");
    }
  }

  public JournalEntry withChain(long seq, String prevHash, String hash) {
    if (isChained()) {
      throw new InvalidJournalEntryException("이미 체인에 기록된 전표입니다.");
    }
    return new JournalEntry(
        seq,
        alleyId,
        occurredAt,
        transactedOn,
        lines,
        memo,
        evidenceHash,
        reversalOf,
        recordedBy,
        approvedBy,
        prevHash,
        hash,
        true);
  }

  public long netDebitOf(Account account) {
    long net = 0L;
    for (LedgerLine line : lines) {
      if (line.account() != account) {
        continue;
      }
      long value = line.amount().value();
      net = line.side() == EntrySide.DEBIT ? Math.addExact(net, value) : Math.subtractExact(net, value);
    }
    return net;
  }

  public Money totalOf(EntrySide side) {
    Money total = Money.ZERO;
    for (LedgerLine line : lines) {
      if (line.side() == side) {
        total = total.plus(line.amount());
      }
    }
    return total;
  }

  public ReceiptNumber receiptNumber() {
    if (!isChained()) {
      throw new InvalidJournalEntryException("체인에 기록되지 않은 전표는 영수증 번호가 없습니다.");
    }
    return ReceiptNumber.of(seq, hash);
  }

  public boolean isChained() {
    return seq != null;
  }

  public boolean isReversal() {
    return reversalOf != null;
  }

  private static List<LedgerLine> validateLines(List<LedgerLine> lines) {
    if (lines == null || lines.size() < MIN_LINES) {
      throw new InvalidJournalEntryException("전표에는 분개가 2개 이상 있어야 합니다.");
    }
    Set<Integer> lineNos = new HashSet<>();
    Money debit = Money.ZERO;
    Money credit = Money.ZERO;
    for (LedgerLine line : lines) {
      Objects.requireNonNull(line, "분개는 null일 수 없습니다.");
      if (!lineNos.add(line.lineNo())) {
        throw new InvalidJournalEntryException("분개 번호가 중복되었습니다: " + line.lineNo());
      }
      if (line.side() == EntrySide.DEBIT) {
        debit = debit.plus(line.amount());
      } else {
        credit = credit.plus(line.amount());
      }
    }
    if (!debit.equals(credit)) {
      throw new UnbalancedJournalEntryException(
          "차변 합계(" + debit + ")와 대변 합계(" + credit + ")가 다릅니다.");
    }
    return lines.stream().sorted(Comparator.comparingInt(LedgerLine::lineNo)).toList();
  }

  private static void validateChain(Long seq, String prevHash, String hash) {
    if (seq == null) {
      if (prevHash != null || hash != null) {
        throw new InvalidJournalEntryException("순번 없이 해시를 가질 수 없습니다.");
      }
      return;
    }
    if (seq < 1) {
      throw new InvalidJournalEntryException("전표 순번은 1 이상이어야 합니다.");
    }
    if (!LedgerText.isHex64(prevHash) || !LedgerText.isHex64(hash)) {
      throw new InvalidJournalEntryException("전표 해시 형식이 올바르지 않습니다.");
    }
  }

  public Long getSeq() {
    return seq;
  }

  public long getAlleyId() {
    return alleyId;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }

  public LocalDate getTransactedOn() {
    return transactedOn;
  }

  public List<LedgerLine> getLines() {
    return lines;
  }

  public String getMemo() {
    return memo;
  }

  public String getEvidenceHash() {
    return evidenceHash;
  }

  public Long getReversalOf() {
    return reversalOf;
  }

  public String getRecordedBy() {
    return recordedBy;
  }

  public String getApprovedBy() {
    return approvedBy;
  }

  public String getPrevHash() {
    return prevHash;
  }

  public String getHash() {
    return hash;
  }
}
