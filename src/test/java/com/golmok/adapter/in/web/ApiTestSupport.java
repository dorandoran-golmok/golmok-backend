package com.golmok.adapter.in.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.golmok.domain.model.LedgerCalendar;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

abstract class ApiTestSupport extends IntegrationTestSupport {

  static final String COUNCIL1 = "council-01";
  static final String COUNCIL2 = "council-02";

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbcTemplate;
  @Autowired StringRedisTemplate redisTemplate;
  @Autowired JsonMapper jsonMapper;

  @BeforeEach
  void resetState() {
    LedgerTestCleaner.reset(ownerJdbc());
    redisTemplate.execute(
        (RedisCallback<Object>)
            connection -> {
              connection.serverCommands().flushAll();
              return null;
            });
  }

  ResultActions postAs(String user, String path, String key, String body) throws Exception {
    var builder =
        post(path).with(httpBasic(user, "test-" + user)).contentType(MediaType.APPLICATION_JSON);
    if (key != null) {
      builder.header("Idempotency-Key", key);
    }
    if (body != null) {
      builder.content(body);
    }
    return mockMvc.perform(builder);
  }

  JsonNode json(ResultActions result) throws Exception {
    return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString());
  }

  String newKey() {
    return UUID.randomUUID().toString();
  }

  static LocalDate todayKst() {
    return LedgerCalendar.dateOf(Instant.now());
  }

  long draftExpense(String drafter, long alleyId, String account, long amount) throws Exception {
    return json(
            postAs(
                    drafter,
                    "/api/admin/fund/expenses",
                    newKey(),
                    """
                    {"alleyId": %d, "account": "%s", "amount": %d, "memo": "지출 기안"}
                    """
                        .formatted(alleyId, account, amount))
                .andExpect(status().isCreated()))
        .get("id")
        .asLong();
  }

  long draftReversal(String drafter, long seq, String reason) throws Exception {
    return json(
            postAs(
                    drafter,
                    "/api/admin/fund/entries/" + seq + "/reversals",
                    newKey(),
                    "{\"reason\": \"" + reason + "\"}")
                .andExpect(status().isCreated()))
        .get("id")
        .asLong();
  }

  ResultActions approve(String approver, long requestId) throws Exception {
    return postAs(approver, "/api/admin/fund/approvals/" + requestId + "/approve", newKey(), null);
  }

  JsonNode deposit(long alleyId, long amount) throws Exception {
    return json(
        postAs(
            COUNCIL1,
            "/api/admin/fund/deposits",
            newKey(),
            """
            {"alleyId": %d, "account": "MERCHANT_CONTRIBUTION", "amount": %d, "memo": "상인 분담금"}
            """
                .formatted(alleyId, amount)));
  }
}
