package com.golmok.adapter.in.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.golmok.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class CorsApiTest extends IntegrationTestSupport {

  @Autowired MockMvc mockMvc;

  @Test
  @DisplayName("허용한 출처의 사전 요청은 Authorization·Idempotency-Key 헤더와 POST를 허용한다")
  void allowedOriginPreflight() throws Exception {
    mockMvc
        .perform(
            options("/api/admin/fund/deposits")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type,idempotency-key"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
        .andExpect(header().string("Access-Control-Allow-Methods", "GET,POST,OPTIONS"));
    mockMvc
        .perform(get("/api/public/alleys").header("Origin", "http://localhost:5173"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
        .andExpect(header().string("Access-Control-Expose-Headers", "Idempotent-Replayed"));
  }

  @Test
  @DisplayName("허용하지 않은 출처는 거절하고 CORS 헤더를 주지 않는다")
  void otherOriginRejected() throws Exception {
    mockMvc
        .perform(
            options("/api/admin/fund/deposits")
                .header("Origin", "https://evil.example")
                .header("Access-Control-Request-Method", "POST"))
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    mockMvc
        .perform(get("/api/public/alleys").header("Origin", "https://evil.example"))
        .andExpect(status().isForbidden());
  }
}
