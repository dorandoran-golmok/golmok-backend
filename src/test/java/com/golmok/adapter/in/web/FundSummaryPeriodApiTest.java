package com.golmok.adapter.in.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FundSummaryPeriodApiTest extends ApiTestSupport {

  private void depositOn(long alleyId, long amount, String transactedOn) throws Exception {
    postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            newKey(),
            """
            {"alleyId": %d, "account": "MERCHANT_CONTRIBUTION", "amount": %d, "transactedOn": "%s"}
            """
                .formatted(alleyId, amount, transactedOn))
        .andExpect(status().isCreated());
  }

  private void expenseOn(long amount, String transactedOn) throws Exception {
    long requestId =
        json(
                postAs(
                        COUNCIL1,
                        "/api/admin/fund/expenses",
                        newKey(),
                        """
                        {"alleyId": 1, "account": "CLEANING", "amount": %d, "transactedOn": "%s"}
                        """
                            .formatted(amount, transactedOn))
                    .andExpect(status().isCreated()))
            .get("id")
            .asLong();
    approve(COUNCIL2, requestId).andExpect(status().isOk());
  }

  @Test
  @DisplayName("from/to를 주면 그 기간 거래일의 입금·지출 합계를, 없으면 전체 합계를 돌려준다")
  void periodTotals() throws Exception {
    depositOn(1L, 100_000L, "2026-10-31");
    depositOn(1L, 50_000L, "2026-11-01");
    depositOn(1L, 30_000L, "2026-11-30");
    depositOn(2L, 999_000L, "2026-11-15");
    expenseOn(20_000L, "2026-11-10");
    expenseOn(5_000L, "2026-12-01");

    mockMvc
        .perform(
            get("/api/public/alleys/1/fund/summary")
                .param("from", "2026-11-01")
                .param("to", "2026-11-30"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.balance").value(155_000))
        .andExpect(jsonPath("$.period.from").value("2026-11-01"))
        .andExpect(jsonPath("$.period.to").value("2026-11-30"))
        .andExpect(jsonPath("$.period.depositTotal").value(80_000))
        .andExpect(jsonPath("$.period.expenseTotal").value(20_000));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.period.from").doesNotExist())
        .andExpect(jsonPath("$.period.depositTotal").value(180_000))
        .andExpect(jsonPath("$.period.expenseTotal").value(25_000));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary").param("from", "2026-12-01"))
        .andExpect(jsonPath("$.period.depositTotal").value(0))
        .andExpect(jsonPath("$.period.expenseTotal").value(5_000));
    mockMvc
        .perform(
            get("/api/public/alleys/1/fund/summary")
                .param("from", "2026-12-01")
                .param("to", "2026-11-01"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("기간 안의 지출 역분개는 그 기간 지출 합계에서 빠진다")
  void reversalNetsWithinPeriod() throws Exception {
    depositOn(1L, 100_000L, "2026-11-01");
    expenseOn(20_000L, "2026-11-10");
    approve(COUNCIL1, draftReversal(COUNCIL2, 2L, "오기입")).andExpect(status().isOk());

    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary").param("from", todayKst().toString()))
        .andExpect(jsonPath("$.period.expenseTotal").value(-20_000));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.period.expenseTotal").value(0))
        .andExpect(jsonPath("$.balance").value(100_000));
  }
}
