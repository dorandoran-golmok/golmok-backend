package com.golmok.adapter.out.external;

import com.golmok.application.port.out.AnchorPublisherPort;
import com.golmok.domain.model.ChainAnchor;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class GithubAnchorPublisher implements AnchorPublisherPort {

  static final String CONTENT_MISMATCH = "content_mismatch";

  private final RestClient restClient;
  private final JsonMapper jsonMapper;
  private final AnchorGithubProperties properties;

  GithubAnchorPublisher(
      RestClient.Builder builder, JsonMapper jsonMapper, AnchorGithubProperties properties) {
    this.restClient =
        builder
            .baseUrl(properties.apiBaseUrl())
            .defaultHeader("Authorization", "Bearer " + properties.token())
            .defaultHeader("Accept", "application/vnd.github+json")
            .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
            .build();
    this.jsonMapper = jsonMapper;
    this.properties = properties;
  }

  @Override
  public boolean enabled() {
    return true;
  }

  @Override
  public Optional<String> fileUrl(LocalDate anchorDate) {
    return Optional.of(
        "https://github.com/%s/blob/%s/%s"
            .formatted(properties.repository(), properties.branch(), AnchorFile.path(anchorDate)));
  }

  @Override
  public PublishResult publish(ChainAnchor anchor) {
    String path = AnchorFile.path(anchor.anchorDate());
    String content = AnchorFile.content(anchor);
    try {
      Remote existing = read(path);
      if (existing.failure() != null) {
        return PublishResult.failed(existing.failure());
      }
      if (existing.body() != null) {
        return compare(existing.body(), content);
      }
      int status = create(path, content, anchor);
      if (status == 200 || status == 201) {
        return PublishResult.ok();
      }
      if (status == 409 || status == 422) {
        Remote raced = read(path);
        if (raced.body() != null) {
          return compare(raced.body(), content);
        }
        return PublishResult.failed(raced.failure() == null ? "http_" + status : raced.failure());
      }
      return PublishResult.failed("http_" + status);
    } catch (ResourceAccessException e) {
      return PublishResult.failed("io");
    } catch (RestClientException e) {
      return PublishResult.failed("client");
    } catch (JacksonException | IllegalArgumentException e) {
      return PublishResult.failed("invalid_body");
    }
  }

  private PublishResult compare(String remote, String local) {
    JsonNode remoteTree = jsonMapper.readTree(remote);
    JsonNode localTree = jsonMapper.readTree(local);
    return remoteTree.equals(localTree)
        ? PublishResult.ok()
        : PublishResult.failed(CONTENT_MISMATCH);
  }

  private Remote read(String path) {
    return restClient
        .get()
        .uri(
            uri ->
                uri.path(contentsPath(path)).queryParam("ref", properties.branch()).build())
        .exchange(
            (request, response) -> {
              HttpStatusCode status = response.getStatusCode();
              if (status.value() == 404) {
                return new Remote(null, null);
              }
              if (!status.is2xxSuccessful()) {
                return new Remote(null, "http_" + status.value());
              }
              JsonNode body = jsonMapper.readTree(response.getBody());
              String encoded = body.path("content").asString("");
              byte[] decoded = Base64.getMimeDecoder().decode(encoded);
              return new Remote(new String(decoded, StandardCharsets.UTF_8), null);
            });
  }

  private int create(String path, String content, ChainAnchor anchor) {
    Map<String, Object> committer = new LinkedHashMap<>();
    committer.put("name", properties.committerName());
    committer.put("email", properties.committerEmail());
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("message", "anchor " + anchor.anchorDate() + " seq " + anchor.lastSeq());
    body.put(
        "content",
        Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8)));
    body.put("branch", properties.branch());
    body.put("committer", committer);
    body.put("author", committer);
    return restClient
        .put()
        .uri(
            uri ->
                uri.path(contentsPath(path)).build())
        .contentType(MediaType.APPLICATION_JSON)
        .body(jsonMapper.writeValueAsString(body))
        .exchange((request, response) -> response.getStatusCode().value());
  }

  private String contentsPath(String path) {
    return "/repos/" + properties.repository() + "/contents/" + path;
  }

  private record Remote(String body, String failure) {}
}
