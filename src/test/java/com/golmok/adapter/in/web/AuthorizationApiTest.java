package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.golmok.adapter.in.cli.CouncilAdminRunner;
import com.golmok.application.port.in.ManageCouncilUseCase;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.http.MediaType;

class AuthorizationApiTest extends ApiTestSupport {

  static final String RESIDENT1 = "resident-01";
  static final String RESIDENT2 = "resident-02";

  @Autowired ManageCouncilUseCase manageCouncil;

  private static final String DEPOSIT_BODY =
      """
      {"alleyId": 1, "account": "MERCHANT_CONTRIBUTION", "amount": 10000, "memo": "상인 분담금"}
      """;

  private int adminCli(String... args) {
    return new CouncilAdminRunner(manageCouncil).execute(new DefaultApplicationArguments(args));
  }

  private long memberIdOf(String user) throws Exception {
    return json(mockMvc.perform(get("/api/me").with(httpBasic(user, "test-" + user))))
        .get("memberId")
        .asLong();
  }

  @Test
  @DisplayName("로그인하지 않거나 비밀번호가 틀리면 401 UNAUTHENTICATED 문제 응답")
  void unauthenticated() throws Exception {
    mockMvc
        .perform(get("/api/admin/fund/approvals"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    mockMvc
        .perform(get("/api/admin/fund/approvals").with(httpBasic(COUNCIL1, "wrong")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    mockMvc
        .perform(get("/api/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  @DisplayName("GUEST는 관리자 API에 403 FORBIDDEN")
  void guestIsForbidden() throws Exception {
    mockMvc
        .perform(get("/api/admin/fund/approvals").with(httpBasic(RESIDENT1, "test-" + RESIDENT1)))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    postAs(RESIDENT1, "/api/admin/fund/deposits", newKey(), DEPOSIT_BODY)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    mockMvc
        .perform(post("/api/me").with(httpBasic(COUNCIL1, "test-" + COUNCIL1)))
        .andExpect(status().isForbidden());
    assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM journal_entry", Long.class)).isZero();
  }

  @Test
  @DisplayName("/api/me는 역할과, 위원이면 공개 코드·표시 이름을 준다")
  void me() throws Exception {
    mockMvc
        .perform(get("/api/me").with(httpBasic(COUNCIL1, "test-" + COUNCIL1)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("COUNCIL"))
        .andExpect(jsonPath("$.council.id").value("council-01"))
        .andExpect(jsonPath("$.council.name").value("협의체 1"));
    mockMvc
        .perform(get("/api/me").with(httpBasic(RESIDENT1, "test-" + RESIDENT1)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("GUEST"))
        .andExpect(jsonPath("$.council").isEmpty());
  }

  @Test
  @DisplayName("협의체 위원이 기안하고 다른 위원이 승인하면 전표의 기록자·승인자는 공개 코드다")
  void actorsArePublicCodes() throws Exception {
    deposit(1, 100_000);
    long requestId = draftExpense(COUNCIL1, 1, "CLEANING", 30_000);
    approve(COUNCIL2, requestId).andExpect(status().isOk());

    var row =
        ownerJdbc()
            .queryForMap(
                "SELECT recorded_by, approved_by FROM journal_entry WHERE approved_by IS NOT NULL");
    assertThat(row).containsEntry("recorded_by", "council-01").containsEntry("approved_by", "council-02");
    mockMvc
        .perform(get("/api/public/alleys/1/fund/entries"))
        .andExpect(jsonPath("$.items[0].actors.recordedBy.id").value("council-01"))
        .andExpect(jsonPath("$.items[0].actors.recordedBy.name").value("협의체 1"))
        .andExpect(jsonPath("$.items[0].actors.approvedBy.id").value("council-02"))
        .andExpect(jsonPath("$.items[0].actors.approvedBy.name").value("협의체 2"));
    assertThat(
            ownerJdbc()
                .queryForList(
                    "SELECT c.public_code FROM council_member c JOIN temporary_login t ON t.member_id = c.member_id "
                        + "WHERE t.username IN ('council-01', 'council-02') ORDER BY 1",
                    String.class))
        .containsExactly("council-01", "council-02");
    assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM journal_entry WHERE recorded_by ~ '^[0-9]+$'", Long.class))
        .isZero();
  }

  @Test
  @DisplayName("admin-cli로 지정하면 관리자 API가 열리고, 해임하면 다시 403")
  void grantThenRevoke() throws Exception {
    long memberId = memberIdOf(RESIDENT2);
    String code = "council-" + UUID.randomUUID().toString().substring(0, 6);

    assertThat(adminCli("--grant-council", "--member-id=" + memberId, "--code=" + code, "--name=임시 위원")).isZero();
    mockMvc
        .perform(get("/api/admin/fund/approvals").with(httpBasic(RESIDENT2, "test-" + RESIDENT2)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/me").with(httpBasic(RESIDENT2, "test-" + RESIDENT2)))
        .andExpect(jsonPath("$.council.id").value(code));
    postAs(RESIDENT2, "/api/admin/fund/deposits", newKey(), DEPOSIT_BODY)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.actors.recordedBy.id").value(code))
        .andExpect(jsonPath("$.actors.recordedBy.name").value("임시 위원"));

    assertThat(adminCli("--revoke-council", "--code=" + code)).isZero();
    mockMvc
        .perform(get("/api/admin/fund/approvals").with(httpBasic(RESIDENT2, "test-" + RESIDENT2)))
        .andExpect(status().isForbidden());
    postAs(RESIDENT2, "/api/admin/fund/deposits", newKey(), DEPOSIT_BODY)
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/me").with(httpBasic(RESIDENT2, "test-" + RESIDENT2)))
        .andExpect(jsonPath("$.role").value("GUEST"))
        .andExpect(jsonPath("$.council").isEmpty());
    mockMvc
        .perform(get("/api/public/alleys/1/fund/entries"))
        .andExpect(jsonPath("$.items[0].actors.recordedBy.id").value(code))
        .andExpect(jsonPath("$.items[0].actors.recordedBy.name").value("임시 위원"));
  }
}
