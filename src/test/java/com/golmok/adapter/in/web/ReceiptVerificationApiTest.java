package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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

    jdbcTemplate.execute("ALTER TABLE ledger_line DISABLE TRIGGER trg_ledger_line_append_only");
    try {
      int updated =
          jdbcTemplate.update(
              "UPDATE ledger_line SET amount = 2000 WHERE journal_entry_id = "
                  + "(SELECT id FROM journal_entry WHERE seq = 2)");
      assertThat(updated).isEqualTo(2);
    } finally {
      jdbcTemplate.execute("ALTER TABLE ledger_line ENABLE TRIGGER trg_ledger_line_append_only");
    }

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
        .andExpect(jsonPath("$.accounts[?(@.account == 'MERCHANT_CONTRIBUTION')].balance").value(4_000));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/entries").param("size", "1000"))
        .andExpect(status().isBadRequest());
  }
}
