package com.golmok.domain.exception;

public class SelfApprovalNotAllowedException extends DomainException {

  public SelfApprovalNotAllowedException(String message) {
    super("SELF_APPROVAL_NOT_ALLOWED", message);
  }
}
