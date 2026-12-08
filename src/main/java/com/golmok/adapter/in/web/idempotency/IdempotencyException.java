package com.golmok.adapter.in.web.idempotency;

import org.springframework.http.HttpStatus;

public class IdempotencyException extends RuntimeException {

  private final HttpStatus status;
  private final String code;

  private IdempotencyException(HttpStatus status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }

  static IdempotencyException missingKey() {
    return new IdempotencyException(
        HttpStatus.BAD_REQUEST,
        "IDEMPOTENCY_KEY_REQUIRED",
        "Idempotency-Key 헤더가 필요합니다. 영문, 숫자, '-', '_', ':', '.'로 1~100자입니다.");
  }

  static IdempotencyException inProgress() {
    return new IdempotencyException(
        HttpStatus.CONFLICT, "IDEMPOTENCY_IN_PROGRESS", "같은 Idempotency-Key로 처리 중인 요청이 있습니다.");
  }

  static IdempotencyException keyReused() {
    return new IdempotencyException(
        HttpStatus.UNPROCESSABLE_CONTENT,
        "IDEMPOTENCY_KEY_REUSED",
        "같은 Idempotency-Key를 다른 요청 본문에 사용할 수 없습니다.");
  }

  public HttpStatus getStatus() {
    return status;
  }

  public String getCode() {
    return code;
  }
}
