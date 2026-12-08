package com.golmok.adapter.out.external;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.out.AnchorPublisherPort.PublishResult;
import com.golmok.domain.model.ChainAnchor;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class GithubAnchorPublisherTest {

  private static final String TOKEN = "test-token-not-real";
  private static final ChainAnchor ANCHOR =
      new ChainAnchor(
          LocalDate.of(2026, 12, 8),
          42,
          "ab".repeat(32),
          Instant.parse("2026-12-08T15:40:00.123456789Z"));

  private final JsonMapper jsonMapper = JsonMapper.builder().build();
  private MockWebServer server;
  private GithubAnchorPublisher publisher;

  @BeforeEach
  void setUp() throws Exception {
    server = new MockWebServer();
    server.start();
    AnchorGithubProperties properties =
        new AnchorGithubProperties(
            TOKEN,
            server.url("/").toString(),
            "dorandoran-golmok/golmok-anchor",
            "main",
            null,
            null,
            null,
            null);
    publisher = new GithubAnchorPublisher(RestClient.builder(), jsonMapper, properties);
  }

  @AfterEach
  void tearDown() {
    server.close();
  }

  private static MockResponse json(int code, String body) {
    return new MockResponse.Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build();
  }

  private static MockResponse existing(String content) {
    String encoded =
        Base64.getMimeEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8));
    return json(
        200,
        "{\"sha\":\"abc\",\"encoding\":\"base64\",\"content\":\""
            + encoded.replace("\r\n", "\\n")
            + "\"}");
  }

  private RecordedRequest take() throws InterruptedException {
    return server.takeRequest(1, TimeUnit.SECONDS);
  }

  @Test
  void createsNewFileAsBot() throws Exception {
    server.enqueue(json(404, "{\"message\":\"Not Found\"}"));
    server.enqueue(json(201, "{\"content\":{}}"));

    PublishResult result = publisher.publish(ANCHOR);

    assertThat(result).isEqualTo(PublishResult.ok());
    RecordedRequest get = take();
    assertThat(get.getMethod()).isEqualTo("GET");
    assertThat(get.getTarget())
        .isEqualTo(
            "/repos/dorandoran-golmok/golmok-anchor/contents/anchors/2026/12/2026-12-08.json?ref=main");
    assertThat(get.getHeaders().get("Authorization")).isEqualTo("Bearer " + TOKEN);
    RecordedRequest put = take();
    assertThat(put.getMethod()).isEqualTo("PUT");
    JsonNode body = jsonMapper.readTree(put.getBody().utf8());
    assertThat(body.path("committer").path("name").asString()).isEqualTo("golmok-anchor-bot");
    assertThat(body.path("author").path("name").asString()).isEqualTo("golmok-anchor-bot");
    assertThat(body.path("branch").asString()).isEqualTo("main");
    assertThat(body.has("sha")).isFalse();
    String content =
        new String(
            Base64.getDecoder().decode(body.path("content").asString()), StandardCharsets.UTF_8);
    JsonNode file = jsonMapper.readTree(content);
    assertThat(file.path("anchorDate").asString()).isEqualTo("2026-12-08");
    assertThat(file.path("lastSeq").asLong()).isEqualTo(42);
    assertThat(file.path("lastHash").asString()).isEqualTo("ab".repeat(32));
    assertThat(file.path("anchoredAt").asString()).isEqualTo("2026-12-08T15:40:00.123456Z");
    assertThat(file.path("specVersion").asInt()).isEqualTo(1);
  }

  @Test
  void sameContentAlreadyPublishedCountsAsPublished() throws Exception {
    server.enqueue(existing(AnchorFile.content(ANCHOR)));

    assertThat(publisher.publish(ANCHOR)).isEqualTo(PublishResult.ok());
    assertThat(server.getRequestCount()).isEqualTo(1);
  }

  @Test
  void differentContentIsNotOverwritten() throws Exception {
    ChainAnchor tampered =
        new ChainAnchor(ANCHOR.anchorDate(), 41, "cd".repeat(32), ANCHOR.anchoredAt());
    server.enqueue(existing(AnchorFile.content(tampered)));

    assertThat(publisher.publish(ANCHOR))
        .isEqualTo(PublishResult.failed(GithubAnchorPublisher.CONTENT_MISMATCH));
    assertThat(server.getRequestCount()).isEqualTo(1);
  }

  @Test
  void serverErrorIsReportedWithStatusOnly() throws Exception {
    server.enqueue(json(503, "{}"));

    assertThat(publisher.publish(ANCHOR)).isEqualTo(PublishResult.failed("http_503"));
  }

  @Test
  void raceOnCreateFallsBackToComparison() throws Exception {
    server.enqueue(json(404, "{}"));
    server.enqueue(json(422, "{\"message\":\"sha wasn't supplied\"}"));
    server.enqueue(existing(AnchorFile.content(ANCHOR)));

    assertThat(publisher.publish(ANCHOR)).isEqualTo(PublishResult.ok());
    assertThat(server.getRequestCount()).isEqualTo(3);
  }

  @Test
  void fileUrlPointsToBlob() {
    assertThat(publisher.fileUrl(LocalDate.of(2026, 1, 5)))
        .contains(
            "https://github.com/dorandoran-golmok/golmok-anchor/blob/main/anchors/2026/01/2026-01-05.json");
  }
}
