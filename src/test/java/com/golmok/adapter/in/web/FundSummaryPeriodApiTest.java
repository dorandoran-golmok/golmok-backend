package com.golmok.adapter.in.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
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
  @DisplayName("지난달 지출을 이번 달에 역분개하면 이번 달 지출은 0, 지출 취소는 그 금액, 순지출은 음수다")
  void expenseReversedNextMonth() throws Exception {
    LocalDate today = todayKst();
    LocalDate thisMonth = today.withDayOfMonth(1);
    LocalDate lastMonthDay = thisMonth.minusDays(10);
    depositOn(1L, 100_000L, lastMonthDay.toString());
    expenseOn(20_000L, lastMonthDay.toString());
    approve(COUNCIL1, draftReversal(COUNCIL2, 2L, "금액 오기입")).andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/public/alleys/1/fund/summary")
                .param("from", thisMonth.toString())
                .param("to", today.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.period.depositTotal").value(0))
        .andExpect(jsonPath("$.period.expenseTotal").value(0))
        .andExpect(jsonPath("$.period.depositReversal").value(0))
        .andExpect(jsonPath("$.period.expenseReversal").value(20_000))
        .andExpect(jsonPath("$.period.reversalTotal").value(20_000))
        .andExpect(jsonPath("$.period.netDeposit").value(0))
        .andExpect(jsonPath("$.period.netExpense").value(-20_000));
    mockMvc
        .perform(
            get("/api/public/alleys/1/fund/summary")
                .param("from", lastMonthDay.withDayOfMonth(1).toString())
                .param("to", thisMonth.minusDays(1).toString()))
        .andExpect(jsonPath("$.period.depositTotal").value(100_000))
        .andExpect(jsonPath("$.period.expenseTotal").value(20_000))
        .andExpect(jsonPath("$.period.expenseReversal").value(0))
        .andExpect(jsonPath("$.period.netExpense").value(20_000));
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.period.expenseTotal").value(20_000))
        .andExpect(jsonPath("$.period.expenseReversal").value(20_000))
        .andExpect(jsonPath("$.period.netExpense").value(0))
        .andExpect(jsonPath("$.balance").value(100_000));
  }

  @Test
  @DisplayName("입금 역분개는 입금 취소로 따로 잡히고 입금 합계는 그대로다")
  void depositReversal() throws Exception {
    LocalDate today = todayKst();
    depositOn(1L, 70_000L, today.toString());
    approve(COUNCIL1, draftReversal(COUNCIL2, 1L, "중복 입금")).andExpect(status().isOk());

    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary").param("from", today.toString()))
        .andExpect(jsonPath("$.period.depositTotal").value(70_000))
        .andExpect(jsonPath("$.period.depositReversal").value(70_000))
        .andExpect(jsonPath("$.period.expenseReversal").value(0))
        .andExpect(jsonPath("$.period.netDeposit").value(0))
        .andExpect(jsonPath("$.balance").value(0));
  }
}
