package com.golmok.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.ChainTail;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.Money;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChainHasherGoldenTest {

  static final String EVIDENCE_HASH =
      "5eaf7dd35e0183dfaa7e7f29821adaf3d502ae35d3af99074b6a7c279f89607c";
  static final String HASH_1 = "39ec46bdfc8490fbc2ba99eb9864d9e803e9853c7aa921cf10eaff653d0709ac";
  static final String HASH_2 = "e2040a9824fb30a24ecd9b2cdbad273a4a2bf5a053e79d963e180fc3db1330cd";
  static final String HASH_3 = "81222ef26129bb084c364a981f344a02a5cf4885e8568e85fe467cc2b3be16b6";

  private final ChainHasher hasher = new ChainHasher();

  static JournalEntry deposit() {
    return JournalEntry.deposit(
        1L,
        Instant.parse("2026-12-08T03:15:30.123456789Z"),
        LocalDate.of(2026, 12, 1),
        Account.MERCHANT_CONTRIBUTION,
        Money.won(150_000),
        "12월 상인 분담금",
        null,
        "council1");
  }

  static JournalEntry expense() {
    return JournalEntry.expense(
        1L,
        Instant.parse("2026-12-08T04:00:00Z"),
        LocalDate.of(2026, 12, 7),
        Account.CLEANING,
        Money.won(40_000),
        "골목 야간 청소",
        EVIDENCE_HASH,
        "council1",
        "council2");
  }

  @Test
  @DisplayName("canonical v1은 규격 순서와 형식을 따른다")
  void canonicalFormat() {
    assertThat(hasher.canonical(deposit(), 1L))
        .isEqualTo(
            "v=1\n"
                + "seq=1\n"
                + "occurredAt=2026-12-08T03:15:30.123456Z\n"
                + "transactedOn=2026-12-01\n"
                + "alleyId=1\n"
                + "line=1|FUND_DEPOSIT|DEBIT|150000\n"
                + "line=2|MERCHANT_CONTRIBUTION|CREDIT|150000\n"
                + "memo=12월 상인 분담금\n"
                + "evidenceHash=\n"
                + "reversalOf=\n"
                + "recordedBy=council1\n"
                + "approvedBy=");
  }

  @Test
  @DisplayName("입금·지출·역분개 고정 입력 세 건은 문서에 적힌 해시를 만든다")
  void goldenHashes() {
    JournalEntry first = hasher.chain(deposit(), ChainTail.genesis());
    assertThat(first.getSeq()).isEqualTo(1L);
    assertThat(first.getPrevHash()).isEqualTo(ChainTail.GENESIS_HASH);
    assertThat(first.getHash()).isEqualTo(HASH_1);

    JournalEntry second = hasher.chain(expense(), new ChainTail(1L, first.getHash()));
    assertThat(hasher.canonical(second, 2L))
        .isEqualTo(
            "v=1\n"
                + "seq=2\n"
                + "occurredAt=2026-12-08T04:00:00.000000Z\n"
                + "transactedOn=2026-12-07\n"
                + "alleyId=1\n"
                + "line=1|CLEANING|DEBIT|40000\n"
                + "line=2|FUND_DEPOSIT|CREDIT|40000\n"
                + "memo=골목 야간 청소\n"
                + "evidenceHash=" + EVIDENCE_HASH + "\n"
                + "reversalOf=\n"
                + "recordedBy=council1\n"
                + "approvedBy=council2");
    assertThat(second.getHash()).isEqualTo(HASH_2);

    JournalEntry reversal =
        second.reverse(Instant.parse("2026-12-08T04:30:00.000001Z"), "증빙 금액 오기입", "council2", "council1");
    JournalEntry third = hasher.chain(reversal, new ChainTail(2L, second.getHash()));
    assertThat(hasher.canonical(third, 3L))
        .isEqualTo(
            "v=1\n"
                + "seq=3\n"
                + "occurredAt=2026-12-08T04:30:00.000001Z\n"
                + "transactedOn=2026-12-08\n"
                + "alleyId=1\n"
                + "line=1|CLEANING|CREDIT|40000\n"
                + "line=2|FUND_DEPOSIT|DEBIT|40000\n"
                + "memo=증빙 금액 오기입\n"
                + "evidenceHash=\n"
                + "reversalOf=2\n"
                + "recordedBy=council2\n"
                + "approvedBy=council1");
    assertThat(third.getHash()).isEqualTo(HASH_3);
  }

  @Test
  @DisplayName("재계산 해시는 저장된 해시와 같다")
  void recomputeMatches() {
    JournalEntry first = hasher.chain(deposit(), ChainTail.genesis());

    assertThat(hasher.recompute(first)).isEqualTo(first.getHash());
  }
}
