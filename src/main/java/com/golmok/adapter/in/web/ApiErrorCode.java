package com.golmok.adapter.in.web;

import java.util.Arrays;
import org.springframework.http.HttpStatus;

public enum ApiErrorCode {
  INVALID_REQUEST(HttpStatus.BAD_REQUEST),
  INVALID_RECEIPT_NUMBER(HttpStatus.BAD_REQUEST),
  INVALID_JOURNAL_ENTRY(HttpStatus.BAD_REQUEST),
  UNBALANCED_JOURNAL_ENTRY(HttpStatus.BAD_REQUEST),
  INVALID_MONEY(HttpStatus.BAD_REQUEST),
  INVALID_APPROVAL_REQUEST(HttpStatus.BAD_REQUEST),
  REJECTION_REASON_REQUIRED(HttpStatus.BAD_REQUEST),
  INVALID_NOISE_QUERY(HttpStatus.BAD_REQUEST),
  INVALID_NOISE_READING(HttpStatus.BAD_REQUEST),
  INVALID_COUNCIL_MEMBER(HttpStatus.BAD_REQUEST),
  IDEMPOTENCY_KEY_REQUIRED(HttpStatus.BAD_REQUEST),
  UNAUTHENTICATED(HttpStatus.UNAUTHORIZED),
  FORBIDDEN(HttpStatus.FORBIDDEN),
  NOT_COUNCIL_MEMBER(HttpStatus.FORBIDDEN),
  SELF_APPROVAL_NOT_ALLOWED(HttpStatus.FORBIDDEN),
  RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND),
  INVALID_APPROVAL_TRANSITION(HttpStatus.CONFLICT),
  INVALID_REVERSAL(HttpStatus.CONFLICT),
  INSUFFICIENT_FUND(HttpStatus.CONFLICT),
  COUNCIL_CODE_TAKEN(HttpStatus.CONFLICT),
  IDEMPOTENCY_IN_PROGRESS(HttpStatus.CONFLICT),
  IDEMPOTENCY_KEY_REUSED(HttpStatus.UNPROCESSABLE_CONTENT);

  private final HttpStatus status;

  ApiErrorCode(HttpStatus status) {
    this.status = status;
  }

  public HttpStatus status() {
    return status;
  }

  public static HttpStatus statusOf(String code) {
    return Arrays.stream(values())
        .filter(value -> value.name().equals(code))
        .map(ApiErrorCode::status)
        .findFirst()
        .orElse(HttpStatus.BAD_REQUEST);
  }
}
