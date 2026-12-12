package com.golmok.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("golmok.cors")
public record CorsProperties(List<String> allowedOrigins) {

  public CorsProperties {
    allowedOrigins =
        allowedOrigins == null
            ? List.of()
            : allowedOrigins.stream().map(String::strip).filter(origin -> !origin.isEmpty()).distinct().toList();
    for (String origin : allowedOrigins) {
      if (!origin.matches("^https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?$")) {
        throw new IllegalStateException(
            "CORS_ALLOWED_ORIGINS에는 http(s)://호스트[:포트] 형식의 출처만 쉼표로 넣을 수 있습니다: " + origin);
      }
    }
  }
}
