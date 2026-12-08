package com.golmok.domain.exception;

public class InvalidReversalException extends DomainException {

  public InvalidReversalException(String message) {
    super("INVALID_REVERSAL", message);
  }
}
