package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.golmok.config.TemporaryAuthConfig;
import com.golmok.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles(value = "prod", inheritProfiles = false)
@TestPropertySource(
    properties = {
      "golmok.noise.grade-thresholds=50,55,60,65",
      "golmok.scheduling.enabled=false",
      "golmok.sdot.collector.enabled=false",
      "golmok.shedlock.environment=golmok-prod-test"
    })
class ProdProfileApiTest extends IntegrationTestSupport {

  @Autowired MockMvc mockMvc;
  @Autowired ApplicationContext context;

  @Test
  @DisplayName("prod에서는 임시 인증이 없고, Swagger UI는 꺼지고 명세는 열린다")
  void prodProfile() throws Exception {
    assertThat(context.getBeanNamesForType(TemporaryAuthConfig.class)).isEmpty();
    mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
    mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/admin/fund/approvals").with(httpBasic("council-01", "test-council-01")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/public/alleys")).andExpect(status().isOk());
  }

  @Test
  @DisplayName("prod에서 CORS_ALLOWED_ORIGINS를 비우면 어떤 출처에도 CORS 허용 헤더를 주지 않는다")
  void noCorsByDefault() throws Exception {
    mockMvc
        .perform(
            options("/api/public/alleys")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET"))
        .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    mockMvc
        .perform(get("/api/public/alleys").header("Origin", "http://localhost:5173"))
        .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
  }
}
