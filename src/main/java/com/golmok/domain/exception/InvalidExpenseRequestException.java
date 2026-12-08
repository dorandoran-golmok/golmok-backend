package com.golmok.domain.exception;

public class InvalidExpenseRequestException extends DomainException {

  public InvalidExpenseRequestException(String message) {
    super("INVALID_EXPENSE_REQUEST", message);
  }
}
