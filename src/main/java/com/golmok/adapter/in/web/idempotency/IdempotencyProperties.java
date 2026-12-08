package com.golmok.adapter.in.web.idempotency;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "golmok.idempotency")
public record IdempotencyProperties(Duration ttl) {

  public IdempotencyProperties {
    if (ttl == null) {
      ttl = Duration.ofHours(24);
    }
  }
}
