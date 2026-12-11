package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.golmok.application.port.in.PublishAnchorUseCase;
import com.golmok.application.port.in.RecordAnchorUseCase;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

class AnchorGithubPublishFlowTest extends IntegrationTestSupport {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 3);
  private static final String PATH =
      "/repos/dorandoran-golmok/golmok-anchor/contents/anchors/2026/12/2026-12-03.json";
  private static final MockWebServer GITHUB = new MockWebServer();

  static {
    try {
      GITHUB.start();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  @DynamicPropertySource
  static void github(DynamicPropertyRegistry registry) {
    registry.add("golmok.anchor.github.token", () -> "test-token");
    registry.add("golmok.anchor.github.api-base-url", () -> GITHUB.url("/").toString());
  }

  @AfterAll
  static void stop() {
    GITHUB.close();
  }

  @Autowired RecordAnchorUseCase recordAnchorUseCase;
  @Autowired PublishAnchorUseCase publishAnchorUseCase;
  @Autowired MockMvc mockMvc;

  private final JdbcTemplate ownerJdbc = ownerJdbc();

  @BeforeEach
  void setUp() {
    LedgerTestCleaner.reset(ownerJdbc);
  }

  private static MockResponse json(int code, String body) {
    return new MockResponse.Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build();
  }

  private Map<String, Object> row() {
    return ownerJdbc.queryForMap(
        "SELECT published_at, publish_attempts, last_publish_error FROM chain_anchor WHERE anchor_date = ?",
        DAY);
  }

  private RecordedRequest take() throws InterruptedException {
    return GITHUB.takeRequest(1, TimeUnit.SECONDS);
  }

  @Test
  @DisplayName("GitHub가 5xx를 주면 앵커는 미발행으로 남고, 재시도에서 새 파일로 발행된다")
  void serverErrorThenRetryPublishes() throws Exception {
    GITHUB.enqueue(json(404, "{\"message\":\"Not Found\"}"));
    GITHUB.enqueue(json(503, "{}"));

    recordAnchorUseCase.recordAnchor(DAY);

    assertThat(take().getTarget()).isEqualTo(PATH + "?ref=main");
    RecordedRequest failedPut = take();
    assertThat(failedPut.getMethod()).isEqualTo("PUT");
    assertThat(failedPut.getTarget()).isEqualTo(PATH);
    assertThat(row())
        .containsEntry("published_at", null)
        .containsEntry("publish_attempts", 1)
        .containsEntry("last_publish_error", "http_503");
    mockMvc
        .perform(get("/api/public/anchors"))
        .andExpect(jsonPath("$.items[0].publishedAt").doesNotExist())
        .andExpect(jsonPath("$.items[0].fileUrl").doesNotExist());

    GITHUB.enqueue(json(404, "{\"message\":\"Not Found\"}"));
    GITHUB.enqueue(json(201, "{\"content\":{}}"));

    assertThat(publishAnchorUseCase.retryUnpublished())
        .isEqualTo(new PublishAnchorUseCase.RetryResult(1, 1));

    assertThat(take().getMethod()).isEqualTo("GET");
    assertThat(take().getMethod()).isEqualTo("PUT");
    assertThat(row().get("published_at")).isNotNull();
    assertThat(row())
        .containsEntry("publish_attempts", 2)
        .containsEntry("last_publish_error", null);
    mockMvc
        .perform(get("/api/public/anchors"))
        .andExpect(jsonPath("$.items[0].publishedAt").exists())
        .andExpect(
            jsonPath("$.items[0].fileUrl")
                .value(
                    "https://github.com/dorandoran-golmok/golmok-anchor/blob/main/anchors/2026/12/2026-12-03.json"));

    assertThat(publishAnchorUseCase.retryUnpublished())
        .isEqualTo(new PublishAnchorUseCase.RetryResult(0, 0));
    assertThat(GITHUB.getRequestCount()).isEqualTo(4);
  }
}
