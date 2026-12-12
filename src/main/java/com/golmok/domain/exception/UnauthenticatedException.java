package com.golmok.domain.exception;

public class UnauthenticatedException extends DomainException {

  public UnauthenticatedException(String message) {
    super("UNAUTHENTICATED", message);
  }
}
