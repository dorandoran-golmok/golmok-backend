package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

class AdminFundApiTest extends ApiTestSupport {

  private static final String DEPOSIT_BODY =
      """
      {"alleyId": 1, "account": "SEOUL_MATCHING", "amount": 500000, "memo": "서울시 매칭"}
      """;

  private long entryCount() {
    return jdbcTemplate.queryForObject("SELECT count(*) FROM journal_entry", Long.class);
  }

  @Test
  @DisplayName("같은 Idempotency-Key로 두 번 입금하면 전표는 1개이고 두 번째는 첫 응답을 재전송한다")
  void idempotentDeposit() throws Exception {
    String key = newKey();

    String first =
        postAs(COUNCIL1, "/api/admin/fund/deposits", key, DEPOSIT_BODY)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String second =
        postAs(COUNCIL1, "/api/admin/fund/deposits", key, DEPOSIT_BODY)
            .andExpect(status().isCreated())
            .andExpect(header().string("Idempotent-Replayed", "true"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(entryCount()).isEqualTo(1L);
    assertThat(jsonMapper.readTree(second)).isEqualTo(jsonMapper.readTree(first));
  }

  @Test
  @DisplayName("같은 키를 다른 본문에 쓰면 422, 키가 없으면 400")
  void idempotencyKeyRules() throws Exception {
    String key = newKey();
    postAs(COUNCIL1, "/api/admin/fund/deposits", key, DEPOSIT_BODY).andExpect(status().isCreated());

    postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            key,
            DEPOSIT_BODY.replace("500000", "600000"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    postAs(COUNCIL1, "/api/admin/fund/deposits", null, DEPOSIT_BODY)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));

    assertThat(entryCount()).isEqualTo(1L);
  }

  @Test
  @DisplayName("실패한 요청은 같은 키로 다시 시도할 수 있다")
  void failedRequestReleasesKey() throws Exception {
    String key = newKey();
    postAs(COUNCIL1, "/api/admin/fund/deposits", key, DEPOSIT_BODY.replace("\"alleyId\": 1", "\"alleyId\": 99"))
        .andExpect(status().isNotFound());

    postAs(COUNCIL1, "/api/admin/fund/deposits", key, DEPOSIT_BODY.replace("\"alleyId\": 1", "\"alleyId\": 99"))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("입금은 요청자를 기록자로 남기고 승인자는 비운다. 거래일 기본값은 오늘(KST)이다")
  void depositActorsAndDefaultDate() throws Exception {
    postAs(COUNCIL1, "/api/admin/fund/deposits", newKey(), DEPOSIT_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.transactedOn").value(todayKst().toString()))
        .andExpect(jsonPath("$.actors.recordedBy.id").value(COUNCIL1))
        .andExpect(jsonPath("$.actors.approvedBy").doesNotExist());
  }

  @Test
  @DisplayName("거래일은 과거 날짜를 받고, KST 기준 미래 날짜는 400")
  void depositTransactedOn() throws Exception {
    postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            newKey(),
            DEPOSIT_BODY.replace("}", ", \"transactedOn\": \"2026-11-30\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.transactedOn").value("2026-11-30"));
    postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            newKey(),
            DEPOSIT_BODY.replace(
                "}", ", \"transactedOn\": \"" + todayKst().plusDays(1) + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_JOURNAL_ENTRY"));
    assertThat(entryCount()).isEqualTo(1L);
  }

  @Test
  @DisplayName("기안자가 직접 승인하면 403, 다른 담당자가 승인하면 지출 전표가 생기고 기록자·승인자가 남는다")
  void makerChecker() throws Exception {
    deposit(1L, 100_000L);
    JsonNode draft =
        json(
            postAs(
                    COUNCIL1,
                    "/api/admin/fund/expenses",
                    newKey(),
                    """
                    {"alleyId": 1, "account": "CLEANING", "amount": 40000, "memo": "야간 청소", "transactedOn": "2026-12-01"}
                    """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("EXPENSE"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.transactedOn").value("2026-12-01"))
                .andExpect(jsonPath("$.drafterId").value(COUNCIL1)));
    long requestId = draft.get("id").asLong();

    approve(COUNCIL1, requestId)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("SELF_APPROVAL_NOT_ALLOWED"));
    assertThat(entryCount()).isEqualTo(1L);

    approve(COUNCIL2, requestId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.request.status").value("APPROVED"))
        .andExpect(jsonPath("$.request.approverId").value(COUNCIL2))
        .andExpect(jsonPath("$.request.journalSeq").value(2))
        .andExpect(jsonPath("$.entry.seq").value(2))
        .andExpect(jsonPath("$.entry.transactedOn").value("2026-12-01"))
        .andExpect(jsonPath("$.entry.actors.recordedBy.id").value(COUNCIL1))
        .andExpect(jsonPath("$.entry.actors.recordedBy.name").value("협의체 1"))
        .andExpect(jsonPath("$.entry.actors.approvedBy.id").value(COUNCIL2))
        .andExpect(jsonPath("$.entry.actors.approvedBy.name").value("협의체 2"))
        .andExpect(jsonPath("$.entry.lines[0].account").value("CLEANING"));

    approve(COUNCIL1, requestId).andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.balance").value(60_000));
  }

  @Test
  @DisplayName("지출 거래일은 기안 시점 날짜가 기본값이고 미래 날짜는 400")
  void expenseTransactedOn() throws Exception {
    deposit(1L, 100_000L);
    long requestId = draftExpense(COUNCIL1, 1L, "CLEANING", 10_000L);

    approve(COUNCIL2, requestId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.request.transactedOn").value(todayKst().toString()))
        .andExpect(jsonPath("$.entry.transactedOn").value(todayKst().toString()));
    postAs(
            COUNCIL1,
            "/api/admin/fund/expenses",
            newKey(),
            """
            {"alleyId": 1, "account": "CLEANING", "amount": 1, "transactedOn": "%s"}
            """
                .formatted(todayKst().plusDays(1)))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("결정된 기안은 다시 승인할 수 없고, 반려에는 사유가 필요하며 본인 기안은 반려할 수 없다")
  void approvalTransitions() throws Exception {
    deposit(1L, 100_000L);
    long requestId = draftExpense(COUNCIL1, 1L, "SOUNDPROOFING", 10_000L);
    String rejectPath = "/api/admin/fund/approvals/" + requestId + "/reject";

    postAs(COUNCIL2, rejectPath, newKey(), "{\"reason\": \"\"}").andExpect(status().isBadRequest());
    postAs(COUNCIL1, rejectPath, newKey(), "{\"reason\": \"취소\"}")
        .andExpect(status().isForbidden());
    postAs(COUNCIL2, rejectPath, newKey(), "{\"reason\": \"견적 재요청\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REJECTED"))
        .andExpect(jsonPath("$.rejectionReason").value("견적 재요청"));
    approve(COUNCIL2, requestId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INVALID_APPROVAL_TRANSITION"));
    approve(COUNCIL2, 999L).andExpect(status().isNotFound());
    assertThat(entryCount()).isEqualTo(1L);
  }

  @Test
  @DisplayName("잔액보다 큰 지출은 승인할 수 없고 기안은 PENDING으로 남는다")
  void insufficientFund() throws Exception {
    deposit(1L, 10_000L);
    long requestId = draftExpense(COUNCIL1, 1L, "OPEN_RESTROOM", 10_001L);

    approve(COUNCIL2, requestId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUND"));
    assertThat(entryCount()).isEqualTo(1L);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT status FROM approval_request WHERE id = ?", String.class, requestId))
        .isEqualTo("PENDING");
  }

  @Test
  @DisplayName("잔액 검사는 골목별이다: 1번 골목에만 입금하고 2번 골목 지출을 승인하면 409, 1번 잔액은 그대로")
  void balanceIsPerAlley() throws Exception {
    deposit(1L, 100_000L);
    long requestId = draftExpense(COUNCIL1, 2L, "CLEANING", 10_000L);

    approve(COUNCIL2, requestId)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUND"));

    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.balance").value(100_000));
    mockMvc
        .perform(get("/api/public/alleys/2/fund/summary"))
        .andExpect(jsonPath("$.balance").value(0));
    assertThat(entryCount()).isEqualTo(1L);
  }

  @Test
  @DisplayName("결재 목록은 기본 PENDING이고 type으로 거를 수 있다")
  void approvalList() throws Exception {
    deposit(1L, 100_000L);
    long expenseId = draftExpense(COUNCIL1, 1L, "CLEANING", 10_000L);
    long reversalId = draftReversal(COUNCIL1, 1L, "금액 오기입");
    long rejectedId = draftExpense(COUNCIL1, 1L, "CLEANING", 20_000L);
    postAs(
            COUNCIL2,
            "/api/admin/fund/approvals/" + rejectedId + "/reject",
            newKey(),
            "{\"reason\": \"중복\"}")
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/admin/fund/approvals").with(httpBasic(COUNCIL2, "test-" + COUNCIL2)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.items[0].id").value(expenseId))
        .andExpect(jsonPath("$.items[1].id").value(reversalId))
        .andExpect(jsonPath("$.items[1].type").value("REVERSAL"))
        .andExpect(jsonPath("$.items[1].targetSeq").value(1));
    mockMvc
        .perform(
            get("/api/admin/fund/approvals")
                .param("type", "REVERSAL")
                .with(httpBasic(COUNCIL2, "test-" + COUNCIL2)))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].id").value(reversalId));
    mockMvc
        .perform(
            get("/api/admin/fund/approvals")
                .param("status", "REJECTED")
                .with(httpBasic(COUNCIL2, "test-" + COUNCIL2)))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].id").value(rejectedId));
    mockMvc.perform(get("/api/admin/fund/approvals")).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("메모 줄바꿈, 비용 계정 입금, 잘못된 계정 코드는 400")
  void validation() throws Exception {
    postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            newKey(),
            "{\"alleyId\": 1, \"account\": \"SEOUL_MATCHING\", \"amount\": 1, \"memo\": \"a\\nseq=9\"}")
        .andExpect(status().isBadRequest());
    postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            newKey(),
            "{\"alleyId\": 1, \"account\": \"CLEANING\", \"amount\": 1}")
        .andExpect(status().isBadRequest());
    postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            newKey(),
            "{\"alleyId\": 1, \"account\": \"UNKNOWN\", \"amount\": 1}")
        .andExpect(status().isBadRequest());
    assertThat(entryCount()).isZero();
  }

  @Test
  @DisplayName("관리자 API는 인증이 필요하고 공개 API는 인증 없이 열린다")
  void security() throws Exception {
    mockMvc
        .perform(
            post("/api/admin/fund/deposits")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", newKey())
                .content(DEPOSIT_BODY))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/public/alleys/1/fund/summary")).andExpect(status().isOk());
    mockMvc.perform(get("/api/public/alleys/1/fund/entries")).andExpect(status().isOk());
    mockMvc.perform(get("/api/public/anchors")).andExpect(status().isOk());
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    mockMvc.perform(get("/api/public/alleys/99/fund/summary")).andExpect(status().isNotFound());
  }
}
