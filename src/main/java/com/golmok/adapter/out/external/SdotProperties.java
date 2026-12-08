package com.golmok.adapter.out.external;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "golmok.sdot")
public record SdotProperties(
    String baseUrl,
    String apiKey,
    String service,
    Integer pageSize,
    Duration connectTimeout,
    Duration readTimeout,
    boolean fake) {

  public SdotProperties {
    baseUrl = baseUrl == null || baseUrl.isBlank() ? "http://openapi.seoul.go.kr:8088" : baseUrl;
    service = service == null || service.isBlank() ? "sDoTEnv" : service;
    pageSize = pageSize == null ? 1000 : pageSize;
    connectTimeout = connectTimeout == null ? Duration.ofSeconds(5) : connectTimeout;
    readTimeout = readTimeout == null ? Duration.ofSeconds(30) : readTimeout;
    if (pageSize < 1 || pageSize > 1000) {
      throw new IllegalArgumentException("golmok.sdot.page-size는 1~1000이어야 합니다.");
    }
  }

  public boolean hasApiKey() {
    return apiKey != null && !apiKey.isBlank();
  }
}
