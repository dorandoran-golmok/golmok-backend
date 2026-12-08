package com.golmok.adapter.out.external;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "golmok.anchor.github")
public record AnchorGithubProperties(
    String token,
    String apiBaseUrl,
    String repository,
    String branch,
    String committerName,
    String committerEmail,
    Duration connectTimeout,
    Duration readTimeout) {

  public AnchorGithubProperties {
    apiBaseUrl = blankToDefault(apiBaseUrl, "https://api.github.com");
    repository = blankToDefault(repository, "dorandoran-golmok/golmok-anchor");
    branch = blankToDefault(branch, "main");
    committerName = blankToDefault(committerName, "golmok-anchor-bot");
    committerEmail = blankToDefault(committerEmail, "golmok-anchor-bot@users.noreply.github.com");
    connectTimeout = connectTimeout == null ? Duration.ofSeconds(5) : connectTimeout;
    readTimeout = readTimeout == null ? Duration.ofSeconds(20) : readTimeout;
    if (!repository.matches("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")) {
      throw new IllegalStateException("golmok.anchor.github.repository는 owner/name 형식이어야 합니다.");
    }
  }

  public boolean hasToken() {
    return token != null && !token.isBlank();
  }

  private static String blankToDefault(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value;
  }
}
