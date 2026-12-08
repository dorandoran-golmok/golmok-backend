package com.golmok.domain.exception;

public class InvalidMoneyException extends DomainException {

  public InvalidMoneyException(String message) {
    super("INVALID_MONEY", message);
  }
}
