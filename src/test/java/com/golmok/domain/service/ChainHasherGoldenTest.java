package com.golmok.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.ChainTail;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.Money;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChainHasherGoldenTest {

  static final String EVIDENCE_HASH =
      "5eaf7dd35e0183dfaa7e7f29821adaf3d502ae35d3af99074b6a7c279f89607c";
  static final String HASH_1 = "fabc1bf47253e3d7248154e9b96b7346042c4d8853289278fd30031c04ee555f";
  static final String HASH_2 = "c93b454f3465b5bfc9e3e898568e4b85ba9ed7346d84f676d3e8f9d36af1af65";
  static final String HASH_3 = "7fad3cd24c13da19cc290d57380ec9f8332898a87c013beb4f011487c1098f5c";

  private final ChainHasher hasher = new ChainHasher();

  static JournalEntry deposit() {
    return JournalEntry.deposit(
        1L,
        Instant.parse("2026-12-08T03:15:30.123456789Z"),
        Account.MERCHANT_CONTRIBUTION,
        Money.won(150_000),
        "12월 상인 분담금",
        null);
  }

  static JournalEntry expense() {
    return JournalEntry.expense(
        1L,
        Instant.parse("2026-12-08T04:00:00Z"),
        Account.CLEANING,
        Money.won(40_000),
        "골목 야간 청소",
        EVIDENCE_HASH);
  }

  @Test
  @DisplayName("canonical 문자열은 규격 순서와 형식을 따른다")
  void canonicalFormat() {
    assertThat(hasher.canonical(deposit(), 1L))
        .isEqualTo(
            "seq=1\n"
                + "occurredAt=2026-12-08T03:15:30.123456Z\n"
                + "alleyId=1\n"
                + "line=1|FUND_DEPOSIT|DEBIT|150000\n"
                + "line=2|MERCHANT_CONTRIBUTION|CREDIT|150000\n"
                + "memo=12월 상인 분담금\n"
                + "evidenceHash=\n"
                + "reversalOf=");
  }

  @Test
  @DisplayName("고정 입력 세 건은 문서에 적힌 해시를 만든다")
  void goldenHashes() {
    JournalEntry first = hasher.chain(deposit(), ChainTail.genesis());
    assertThat(first.getSeq()).isEqualTo(1L);
    assertThat(first.getPrevHash()).isEqualTo(ChainTail.GENESIS_HASH);
    assertThat(first.getHash()).isEqualTo(HASH_1);

    JournalEntry second = hasher.chain(expense(), new ChainTail(1L, first.getHash()));
    assertThat(second.getHash()).isEqualTo(HASH_2);

    JournalEntry reversal =
        second.reverse(Instant.parse("2026-12-08T04:30:00.000001Z"), null);
    JournalEntry third = hasher.chain(reversal, new ChainTail(2L, second.getHash()));
    assertThat(hasher.canonical(third, 3L))
        .isEqualTo(
            "seq=3\n"
                + "occurredAt=2026-12-08T04:30:00.000001Z\n"
                + "alleyId=1\n"
                + "line=1|CLEANING|CREDIT|40000\n"
                + "line=2|FUND_DEPOSIT|DEBIT|40000\n"
                + "memo=\n"
                + "evidenceHash=\n"
                + "reversalOf=2");
    assertThat(third.getHash()).isEqualTo(HASH_3);
  }

  @Test
  @DisplayName("재계산 해시는 저장된 해시와 같다")
  void recomputeMatches() {
    JournalEntry first = hasher.chain(deposit(), ChainTail.genesis());

    assertThat(hasher.recompute(first)).isEqualTo(first.getHash());
  }
}
