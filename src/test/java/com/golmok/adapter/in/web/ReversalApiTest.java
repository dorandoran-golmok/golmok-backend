package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReversalApiTest extends ApiTestSupport {

  private long entryCount() {
    return jdbcTemplate.queryForObject("SELECT count(*) FROM journal_entry", Long.class);
  }

  private String reversalPath(long seq) {
    return "/api/admin/fund/entries/" + seq + "/reversals";
  }

  @Test
  @DisplayName("역분개는 기안만 만들고 전표는 승인 전까지 생기지 않는다")
  void draftCreatesPendingRequestOnly() throws Exception {
    deposit(1L, 30_000L);

    postAs(COUNCIL1, reversalPath(1), newKey(), "{\"reason\": \"금액 오기입\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.type").value("REVERSAL"))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(jsonPath("$.targetSeq").value(1))
        .andExpect(jsonPath("$.alleyId").value(1))
        .andExpect(jsonPath("$.memo").value("금액 오기입"))
        .andExpect(jsonPath("$.drafterId").value(COUNCIL1));

    assertThat(entryCount()).isEqualTo(1L);
  }

  @Test
  @DisplayName("본인 역분개 기안은 승인 403, 다른 담당자가 승인하면 상쇄 전표가 생긴다")
  void makerCheckerReversal() throws Exception {
    deposit(1L, 30_000L);
    long requestId = draftReversal(COUNCIL1, 1L, "금액 오기입");

    approve(COUNCIL1, requestId)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("SELF_APPROVAL_NOT_ALLOWED"));
    assertThat(entryCount()).isEqualTo(1L);

    approve(COUNCIL2, requestId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.request.status").value("APPROVED"))
        .andExpect(jsonPath("$.request.journalSeq").value(2))
        .andExpect(jsonPath("$.entry.seq").value(2))
        .andExpect(jsonPath("$.entry.reversalOf").value(1))
        .andExpect(jsonPath("$.entry.memo").value("금액 오기입"))
        .andExpect(jsonPath("$.entry.transactedOn").value(todayKst().toString()))
        .andExpect(jsonPath("$.entry.actors.recordedBy.id").value(COUNCIL1))
        .andExpect(jsonPath("$.entry.actors.approvedBy.id").value(COUNCIL2))
        .andExpect(jsonPath("$.entry.lines[0].side").value("CREDIT"));

    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.balance").value(0));
  }

  @Test
  @DisplayName("대기 중 역분개가 있거나 이미 역분개된 전표, 역분개 전표는 409, 없는 전표는 404")
  void draftRules() throws Exception {
    deposit(1L, 30_000L);
    long requestId = draftReversal(COUNCIL1, 1L, "금액 오기입");

    postAs(COUNCIL2, reversalPath(1), newKey(), "{\"reason\": \"중복\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INVALID_REVERSAL"));

    approve(COUNCIL2, requestId).andExpect(status().isOk());

    postAs(COUNCIL2, reversalPath(1), newKey(), "{\"reason\": \"다시\"}")
        .andExpect(status().isConflict());
    postAs(COUNCIL2, reversalPath(2), newKey(), "{\"reason\": \"역분개의 역분개\"}")
        .andExpect(status().isConflict());
    postAs(COUNCIL2, reversalPath(99), newKey(), "{\"reason\": \"없음\"}")
        .andExpect(status().isNotFound());
    postAs(COUNCIL2, reversalPath(1), newKey(), "{\"reason\": \"\"}")
        .andExpect(status().isBadRequest());
    assertThat(entryCount()).isEqualTo(2L);
  }

  @Test
  @DisplayName("반려된 역분개 뒤에는 다시 기안할 수 있다")
  void redraftAfterRejection() throws Exception {
    deposit(1L, 30_000L);
    long requestId = draftReversal(COUNCIL1, 1L, "금액 오기입");
    postAs(
            COUNCIL2,
            "/api/admin/fund/approvals/" + requestId + "/reject",
            newKey(),
            "{\"reason\": \"원 전표가 맞음\"}")
        .andExpect(status().isOk());

    postAs(COUNCIL1, reversalPath(1), newKey(), "{\"reason\": \"재확인 후 오기입\"}")
        .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("승인 시점에 역분개로 골목 잔액이 음수가 되면 409")
  void insufficientFundOnApproval() throws Exception {
    deposit(1L, 30_000L);
    long expenseId = draftExpense(COUNCIL1, 1L, "CLEANING", 20_000L);
    approve(COUNCIL2, expenseId).andExpect(status().isOk());
    long reversalId = draftReversal(COUNCIL1, 1L, "입금 취소");

    approve(COUNCIL2, reversalId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUND"));

    assertThat(entryCount()).isEqualTo(2L);
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.balance").value(10_000));
  }

  @Test
  @DisplayName("지출 역분개는 잔액을 되돌린다")
  void reverseExpense() throws Exception {
    deposit(1L, 30_000L);
    long expenseId = draftExpense(COUNCIL1, 1L, "CLEANING", 20_000L);
    approve(COUNCIL2, expenseId).andExpect(status().isOk());
    long reversalId = draftReversal(COUNCIL2, 2L, "증빙 금액 오기입");

    approve(COUNCIL1, reversalId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.entry.reversalOf").value(2))
        .andExpect(jsonPath("$.entry.actors.recordedBy.id").value(COUNCIL2))
        .andExpect(jsonPath("$.entry.actors.approvedBy.id").value(COUNCIL1));

    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.balance").value(30_000))
        .andExpect(jsonPath("$.entryCount").value(3));
  }
}
