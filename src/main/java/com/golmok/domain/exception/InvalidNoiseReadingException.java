package com.golmok.domain.exception;

public class InvalidNoiseReadingException extends DomainException {

  public InvalidNoiseReadingException(String message) {
    super("INVALID_NOISE_READING", message);
  }
}
