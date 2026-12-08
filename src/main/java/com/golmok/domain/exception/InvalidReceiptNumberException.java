package com.golmok.domain.exception;

public class InvalidReceiptNumberException extends DomainException {

  public InvalidReceiptNumberException(String message) {
    super("INVALID_RECEIPT_NUMBER", message);
  }
}
