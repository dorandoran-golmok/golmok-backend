package com.golmok.adapter.in.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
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

  static final String COUNCIL1 = "council1";
  static final String COUNCIL2 = "council2";

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbcTemplate;
  @Autowired StringRedisTemplate redisTemplate;
  @Autowired JsonMapper jsonMapper;

  @BeforeEach
  void resetState() {
    LedgerTestCleaner.reset(jdbcTemplate);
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
