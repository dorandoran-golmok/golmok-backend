package com.golmok.domain.exception;

public class InvalidNoiseQueryException extends DomainException {

  public InvalidNoiseQueryException(String message) {
    super("INVALID_NOISE_QUERY", message);
  }
}
