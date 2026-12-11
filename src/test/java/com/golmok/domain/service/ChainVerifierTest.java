package com.golmok.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.ChainTail;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.LedgerLine;
import com.golmok.domain.model.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChainVerifierTest {

  private final ChainHasher hasher = new ChainHasher();
  private final ChainVerifier verifier = new ChainVerifier(hasher);

  private List<JournalEntry> chainOf(int count) {
    List<JournalEntry> entries = new ArrayList<>();
    ChainTail tail = ChainTail.genesis();
    for (int i = 0; i < count; i++) {
      JournalEntry entry =
          hasher.chain(
              JournalEntry.deposit(
                  1L,
                  Instant.parse("2026-12-08T00:00:00Z").plusSeconds(i),
                  LocalDate.of(2026, 12, 8),
                  Account.SEOUL_MATCHING,
                  Money.won(1_000L + i),
                  null,
                  null,
                  "council-01"),
              tail);
      entries.add(entry);
      tail = new ChainTail(entry.getSeq(), entry.getHash());
    }
    return entries;
  }

  @Test
  @DisplayName("정상 체인은 통과한다")
  void intact() {
    assertThat(verifier.verify(chainOf(5), 5L).intact()).isTrue();
    assertThat(verifier.verify(chainOf(5), 3L).verifiedUpToSeq()).isEqualTo(3L);
  }

  @Test
  @DisplayName("금액이 바뀐 전표를 찾아낸다")
  void detectsTamperedAmount() {
    List<JournalEntry> entries = chainOf(5);
    JournalEntry original = entries.get(2);
    entries.set(
        2,
        JournalEntry.reconstruct(
            original.getSeq(),
            original.getAlleyId(),
            original.getOccurredAt(),
            original.getTransactedOn(),
            List.of(
                LedgerLine.debit(1, Account.FUND_DEPOSIT, Money.won(9_999_999)),
                LedgerLine.credit(2, Account.SEOUL_MATCHING, Money.won(9_999_999))),
            original.getMemo(),
            original.getEvidenceHash(),
            original.getReversalOf(),
            original.getRecordedBy(),
            original.getApprovedBy(),
            original.getPrevHash(),
            original.getHash()));

    ChainVerification result = verifier.verify(entries, 5L);

    assertThat(result.intact()).isFalse();
    assertThat(result.brokenAtSeq()).isEqualTo(3L);
    assertThat(result.verifiedUpToSeq()).isEqualTo(2L);
  }

  @Test
  @DisplayName("빠진 순번을 찾아낸다")
  void detectsGap() {
    List<JournalEntry> entries = chainOf(5);
    entries.remove(1);

    ChainVerification result = verifier.verify(entries, 5L);

    assertThat(result.intact()).isFalse();
    assertThat(result.brokenAtSeq()).isEqualTo(2L);
  }

  @Test
  @DisplayName("요청한 순번까지 전표가 없으면 실패한다")
  void detectsMissingTail() {
    ChainVerification result = verifier.verify(chainOf(2), 3L);

    assertThat(result.intact()).isFalse();
    assertThat(result.brokenAtSeq()).isEqualTo(3L);
  }
}
