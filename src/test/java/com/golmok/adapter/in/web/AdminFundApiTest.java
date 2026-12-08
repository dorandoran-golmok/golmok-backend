package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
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
  @DisplayName("기안자가 직접 승인하면 403, 다른 담당자가 승인하면 지출 전표가 생긴다")
  void makerChecker() throws Exception {
    deposit(1L, 100_000L);
    JsonNode draft =
        json(
            postAs(
                    COUNCIL1,
                    "/api/admin/fund/expenses",
                    newKey(),
                    """
                    {"alleyId": 1, "account": "CLEANING", "amount": 40000, "memo": "야간 청소"}
                    """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.drafterId").value(COUNCIL1)));
    long requestId = draft.get("id").asLong();

    postAs(COUNCIL1, "/api/admin/fund/expenses/" + requestId + "/approve", newKey(), null)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("SELF_APPROVAL_NOT_ALLOWED"));
    assertThat(entryCount()).isEqualTo(1L);

    postAs(COUNCIL2, "/api/admin/fund/expenses/" + requestId + "/approve", newKey(), null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.request.status").value("APPROVED"))
        .andExpect(jsonPath("$.request.approverId").value(COUNCIL2))
        .andExpect(jsonPath("$.request.journalSeq").value(2))
        .andExpect(jsonPath("$.entry.seq").value(2))
        .andExpect(jsonPath("$.entry.lines[0].account").value("CLEANING"));

    postAs(COUNCIL1, "/api/admin/fund/expenses/" + requestId + "/approve", newKey(), null)
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.balance").value(60_000));
  }

  @Test
  @DisplayName("결정된 기안은 다시 승인할 수 없고, 반려에는 사유가 필요하다")
  void approvalTransitions() throws Exception {
    deposit(1L, 100_000L);
    long requestId =
        json(
                postAs(
                    COUNCIL1,
                    "/api/admin/fund/expenses",
                    newKey(),
                    """
                    {"alleyId": 1, "account": "SOUNDPROOFING", "amount": 10000}
                    """))
            .get("id")
            .asLong();

    postAs(COUNCIL2, "/api/admin/fund/expenses/" + requestId + "/reject", newKey(), "{\"reason\": \"\"}")
        .andExpect(status().isBadRequest());
    postAs(COUNCIL2, "/api/admin/fund/expenses/" + requestId + "/reject", newKey(), "{\"reason\": \"견적 재요청\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REJECTED"))
        .andExpect(jsonPath("$.rejectionReason").value("견적 재요청"));
    postAs(COUNCIL2, "/api/admin/fund/expenses/" + requestId + "/approve", newKey(), null)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INVALID_APPROVAL_TRANSITION"));
    assertThat(entryCount()).isEqualTo(1L);
  }

  @Test
  @DisplayName("잔액보다 큰 지출은 승인할 수 없다")
  void insufficientFund() throws Exception {
    deposit(1L, 10_000L);
    long requestId =
        json(
                postAs(
                    COUNCIL1,
                    "/api/admin/fund/expenses",
                    newKey(),
                    """
                    {"alleyId": 1, "account": "OPEN_RESTROOM", "amount": 10001}
                    """))
            .get("id")
            .asLong();

    postAs(COUNCIL2, "/api/admin/fund/expenses/" + requestId + "/approve", newKey(), null)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUND"));
    assertThat(entryCount()).isEqualTo(1L);
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT status FROM expense_approval_request WHERE id = ?", String.class, requestId))
        .isEqualTo("PENDING");
  }

  @Test
  @DisplayName("역분개는 원 전표를 상쇄하고 같은 전표를 두 번 역분개할 수 없다")
  void reverse() throws Exception {
    deposit(1L, 30_000L);

    postAs(COUNCIL1, "/api/admin/fund/entries/1/reverse", newKey(), "{\"memo\": \"금액 오기입\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.seq").value(2))
        .andExpect(jsonPath("$.reversalOf").value(1))
        .andExpect(jsonPath("$.lines[0].side").value("CREDIT"));
    postAs(COUNCIL2, "/api/admin/fund/entries/1/reverse", newKey(), "{\"memo\": \"중복\"}")
        .andExpect(status().isConflict());
    postAs(COUNCIL2, "/api/admin/fund/entries/2/reverse", newKey(), "{\"memo\": \"역분개의 역분개\"}")
        .andExpect(status().isConflict());

    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(jsonPath("$.balance").value(0));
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
