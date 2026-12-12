package com.golmok.domain.exception;

public class InvalidCouncilMemberException extends DomainException {

  public InvalidCouncilMemberException(String message) {
    super("INVALID_COUNCIL_MEMBER", message);
  }
}
