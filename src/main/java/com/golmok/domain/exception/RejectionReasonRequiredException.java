package com.golmok.domain.exception;

public class RejectionReasonRequiredException extends DomainException {

  public RejectionReasonRequiredException(String message) {
    super("REJECTION_REASON_REQUIRED", message);
  }
}
