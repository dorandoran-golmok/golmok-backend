package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

class ReceiptVerificationApiTest extends ApiTestSupport {

  @Test
  @DisplayName("영수증 조회는 전표, 해시 일치, 1번부터의 체인 연결을 함께 돌려준다")
  void validReceipt() throws Exception {
    deposit(1L, 10_000L);
    JsonNode second = deposit(2L, 20_000L);
    String receiptNo = second.get("receiptNo").asString();

    mockMvc
        .perform(get("/api/public/receipts/" + receiptNo))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(true))
        .andExpect(jsonPath("$.entry.seq").value(2))
        .andExpect(jsonPath("$.hashCheck.matches").value(true))
        .andExpect(jsonPath("$.hashCheck.receiptHashPrefixMatches").value(true))
        .andExpect(jsonPath("$.chainCheck.intact").value(true))
        .andExpect(jsonPath("$.chainCheck.verifiedUpToSeq").value(2))
        .andExpect(jsonPath("$.currentChainTail.seq").value(2));
  }

  @Test
  @DisplayName("트리거를 끄고 금액을 바꾸면 영수증 검증이 불일치를 반환한다")
  void detectsTampering() throws Exception {
    deposit(1L, 10_000L);
    String tamperedReceipt = deposit(1L, 20_000L).get("receiptNo").asString();
    String laterReceipt = deposit(1L, 30_000L).get("receiptNo").asString();

    int updated =
        tamper(
            "ledger_line",
            "UPDATE ledger_line SET amount = 2000 WHERE journal_entry_id = "
                + "(SELECT id FROM journal_entry WHERE seq = 2)");
    assertThat(updated).isEqualTo(2);

    mockMvc
        .perform(get("/api/public/receipts/" + tamperedReceipt))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.hashCheck.matches").value(false))
        .andExpect(jsonPath("$.chainCheck.intact").value(false))
        .andExpect(jsonPath("$.chainCheck.brokenAtSeq").value(2));
    mockMvc
        .perform(get("/api/public/receipts/" + laterReceipt))
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.hashCheck.matches").value(true))
        .andExpect(jsonPath("$.chainCheck.intact").value(false))
        .andExpect(jsonPath("$.chainCheck.verifiedUpToSeq").value(1))
        .andExpect(jsonPath("$.chainCheck.brokenAtSeq").value(2));
  }

  @Test
  @DisplayName("승인자를 바꾸면 해시가 불일치한다")
  void detectsApprovedByTampering() throws Exception {
    deposit(1L, 10_000L);
    String receipt = deposit(1L, 20_000L).get("receiptNo").asString();

    tamper("journal_entry", "UPDATE journal_entry SET approved_by = 'council-02' WHERE seq = 2");

    mockMvc
        .perform(get("/api/public/receipts/" + receipt))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.entry.actors.approvedBy.id").value("council-02"))
        .andExpect(jsonPath("$.hashCheck.matches").value(false))
        .andExpect(jsonPath("$.chainCheck.brokenAtSeq").value(2));
  }

  @Test
  @DisplayName("거래일을 바꾸면 해시가 불일치한다")
  void detectsTransactedOnTampering() throws Exception {
    String receipt = deposit(1L, 10_000L).get("receiptNo").asString();

    tamper("journal_entry", "UPDATE journal_entry SET transacted_on = '2020-01-01' WHERE seq = 1");

    mockMvc
        .perform(get("/api/public/receipts/" + receipt))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.entry.transactedOn").value("2020-01-01"))
        .andExpect(jsonPath("$.hashCheck.matches").value(false))
        .andExpect(jsonPath("$.chainCheck.brokenAtSeq").value(1));
  }

  @Test
  @DisplayName("분개 한 줄만 바꿔 차대가 맞지 않아도 500이 아니라 불일치로 응답한다")
  void unbalancedTamperingIsReported() throws Exception {
    String receipt = deposit(1L, 10_000L).get("receiptNo").asString();

    tamper(
        "ledger_line",
        "UPDATE ledger_line SET amount = 1 WHERE line_no = 1 AND journal_entry_id = "
            + "(SELECT id FROM journal_entry WHERE seq = 1)");

    mockMvc
        .perform(get("/api/public/receipts/" + receipt))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.hashCheck.matches").value(false));
  }

  @Test
  @DisplayName("영수증의 canonical은 v1 형식이다")
  void canonicalIsV1() throws Exception {
    String receipt = deposit(1L, 10_000L).get("receiptNo").asString();

    String canonical =
        json(mockMvc.perform(get("/api/public/receipts/" + receipt)))
            .get("hashCheck")
            .get("canonical")
            .asString();

    assertThat(canonical.split("\n"))
        .startsWith("v=1", "seq=1")
        .contains("transactedOn=" + todayKst(), "recordedBy=council-01", "approvedBy=");
  }

  @Test
  @DisplayName("해시 접두어가 다른 영수증은 불일치로, 형식이 틀리면 400, 없는 순번은 404")
  void receiptNumberRules() throws Exception {
    deposit(1L, 10_000L);

    mockMvc
        .perform(get("/api/public/receipts/R-1-00000000"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.valid").value(false))
        .andExpect(jsonPath("$.hashCheck.receiptHashPrefixMatches").value(false))
        .andExpect(jsonPath("$.hashCheck.matches").value(true));
    mockMvc
        .perform(get("/api/public/receipts/R-1-XYZ"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_RECEIPT_NUMBER"));
    mockMvc.perform(get("/api/public/receipts/R-9-00000000")).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("전표 목록은 골목별로 최신순 페이지를 돌려준다")
  void entriesPage() throws Exception {
    deposit(1L, 1_000L);
    deposit(2L, 2_000L);
    deposit(1L, 3_000L);

    mockMvc
        .perform(get("/api/public/alleys/1/fund/entries").param("size", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].seq").value(3))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.balance").value(4_000))
        .andExpect(jsonPath("$.entryCount").value(2))
        .andExpect(jsonPath("$.lastTransactedOn").value(todayKst().toString()))
        .andExpect(jsonPath("$.accounts[?(@.account == 'MERCHANT_CONTRIBUTION')].balance").value(4_000));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/entries").param("size", "1000"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("전표 목록은 거래일 from/to로 거르고 seq 내림차순을 유지한다")
  void entriesFilteredByTransactedOn() throws Exception {
    depositOn(1L, "2026-11-01");
    depositOn(1L, "2026-11-15");
    depositOn(1L, "2026-11-05");
    depositOn(1L, "2026-11-30");

    mockMvc
        .perform(
            get("/api/public/alleys/1/fund/entries")
                .param("from", "2026-11-05")
                .param("to", "2026-11-15"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.items[0].seq").value(3))
        .andExpect(jsonPath("$.items[0].transactedOn").value("2026-11-05"))
        .andExpect(jsonPath("$.items[1].seq").value(2));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/entries").param("from", "2026-11-15"))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.items[0].seq").value(4));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/entries").param("to", "2026-11-01"))
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc
        .perform(
            get("/api/public/alleys/1/fund/entries")
                .param("from", "2026-11-30")
                .param("to", "2026-11-01"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/public/alleys/1/fund/entries").param("from", "2026-13-01"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.lastTransactedOn").value("2026-11-30"));
  }

  private void depositOn(long alleyId, String transactedOn) throws Exception {
    postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            newKey(),
            """
            {"alleyId": %d, "account": "MERCHANT_CONTRIBUTION", "amount": 1000, "transactedOn": "%s"}
            """
                .formatted(alleyId, transactedOn))
        .andExpect(status().isCreated());
  }

  private int tamper(String table, String sql) {
    JdbcTemplate owner = ownerJdbc();
    owner.execute("ALTER TABLE " + table + " DISABLE TRIGGER USER");
    try {
      return owner.update(sql);
    } finally {
      owner.execute("ALTER TABLE " + table + " ENABLE TRIGGER USER");
    }
  }
}
