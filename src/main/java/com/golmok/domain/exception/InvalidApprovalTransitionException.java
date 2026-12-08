package com.golmok.domain.exception;

public class InvalidApprovalTransitionException extends DomainException {

  public InvalidApprovalTransitionException(String message) {
    super("INVALID_APPROVAL_TRANSITION", message);
  }
}
