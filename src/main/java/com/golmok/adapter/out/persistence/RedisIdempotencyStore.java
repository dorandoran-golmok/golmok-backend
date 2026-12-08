package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.IdempotencyStorePort;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
class RedisIdempotencyStore implements IdempotencyStorePort {

  private final StringRedisTemplate redisTemplate;
  private final JsonMapper jsonMapper;

  @Override
  public boolean reserve(String key, String fingerprint, Duration ttl) {
    String value = jsonMapper.writeValueAsString(new IdempotencyRecord(fingerprint, null, null));
    return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, value, ttl));
  }

  @Override
  public Optional<IdempotencyRecord> find(String key) {
    return Optional.ofNullable(redisTemplate.opsForValue().get(key))
        .map(value -> jsonMapper.readValue(value, IdempotencyRecord.class));
  }

  @Override
  public void complete(String key, IdempotencyRecord record, Duration ttl) {
    redisTemplate.opsForValue().set(key, jsonMapper.writeValueAsString(record), ttl);
  }

  @Override
  public void release(String key) {
    redisTemplate.delete(key);
  }
}
