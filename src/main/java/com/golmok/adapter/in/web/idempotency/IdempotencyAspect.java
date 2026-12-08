package com.golmok.adapter.in.web.idempotency;

import com.golmok.application.port.out.IdempotencyStorePort;
import com.golmok.application.port.out.IdempotencyStorePort.IdempotencyRecord;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

@Aspect
@Component
@RequiredArgsConstructor
public class IdempotencyAspect {

  public static final String HEADER = "Idempotency-Key";
  public static final String REPLAYED_HEADER = "Idempotent-Replayed";

  private static final Pattern KEY_FORMAT = Pattern.compile("^[A-Za-z0-9_\\-:.]{1,100}$");
  private static final String KEY_PREFIX = "idempotency:";

  private final IdempotencyStorePort idempotencyStorePort;
  private final IdempotencyProperties idempotencyProperties;
  private final JsonMapper jsonMapper;

  @Around("@annotation(com.golmok.adapter.in.web.idempotency.Idempotent)")
  public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
    HttpServletRequest request = currentRequest();
    String key = request.getHeader(HEADER);
    if (key == null || !KEY_FORMAT.matcher(key).matches()) {
      throw IdempotencyException.missingKey();
    }
    String storeKey = storeKey(request, key);
    String fingerprint = fingerprint(joinPoint.getArgs());

    if (!idempotencyStorePort.reserve(storeKey, fingerprint, idempotencyProperties.ttl())) {
      return replay(storeKey, fingerprint);
    }
    try {
      Object result = joinPoint.proceed();
      ResponseEntity<?> response = (ResponseEntity<?>) result;
      idempotencyStorePort.complete(
          storeKey,
          new IdempotencyRecord(
              fingerprint, response.getStatusCode().value(), jsonMapper.writeValueAsString(response.getBody())),
          idempotencyProperties.ttl());
      return result;
    } catch (Throwable e) {
      idempotencyStorePort.release(storeKey);
      throw e;
    }
  }

  private ResponseEntity<String> replay(String storeKey, String fingerprint) {
    Optional<IdempotencyRecord> found = idempotencyStorePort.find(storeKey);
    if (found.isEmpty()) {
      throw IdempotencyException.inProgress();
    }
    IdempotencyRecord record = found.get();
    if (!record.fingerprint().equals(fingerprint)) {
      throw IdempotencyException.keyReused();
    }
    if (!record.completed()) {
      throw IdempotencyException.inProgress();
    }
    return ResponseEntity.status(record.status())
        .contentType(MediaType.APPLICATION_JSON)
        .header(REPLAYED_HEADER, "true")
        .body(record.body());
  }

  private String storeKey(HttpServletRequest request, String key) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    String actor = authentication == null ? "anonymous" : authentication.getName();
    return KEY_PREFIX + actor + ":" + request.getMethod() + ":" + request.getRequestURI() + ":" + key;
  }

  private String fingerprint(Object[] args) {
    Object[] payload =
        Arrays.stream(args)
            .filter(arg -> !(arg instanceof Principal) && !(arg instanceof HttpServletRequest))
            .toArray();
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256")
              .digest(jsonMapper.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
    }
  }

  private HttpServletRequest currentRequest() {
    if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
      throw new IllegalStateException("@Idempotent는 HTTP 요청 처리 중에만 사용할 수 있습니다.");
    }
    return attributes.getRequest();
  }
}
