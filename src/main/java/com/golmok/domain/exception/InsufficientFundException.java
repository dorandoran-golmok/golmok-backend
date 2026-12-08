package com.golmok.domain.exception;

public class InsufficientFundException extends DomainException {

  public InsufficientFundException(String message) {
    super("INSUFFICIENT_FUND", message);
  }
}
