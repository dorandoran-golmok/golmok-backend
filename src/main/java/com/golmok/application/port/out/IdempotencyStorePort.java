package com.golmok.application.port.out;

import java.time.Duration;
import java.util.Optional;

public interface IdempotencyStorePort {

  boolean reserve(String key, String fingerprint, Duration ttl);

  Optional<IdempotencyRecord> find(String key);

  void complete(String key, IdempotencyRecord record, Duration ttl);

  void release(String key);

  record IdempotencyRecord(String fingerprint, Integer status, String body) {

    public boolean completed() {
      return status != null;
    }
  }
}
