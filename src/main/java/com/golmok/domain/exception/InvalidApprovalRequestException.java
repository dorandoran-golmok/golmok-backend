package com.golmok.domain.exception;

public class InvalidApprovalRequestException extends DomainException {

  public InvalidApprovalRequestException(String message) {
    super("INVALID_APPROVAL_REQUEST", message);
  }
}
