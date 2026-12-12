package com.golmok.domain.exception;

public class NotCouncilMemberException extends DomainException {

  public NotCouncilMemberException(String message) {
    super("NOT_COUNCIL_MEMBER", message);
  }
}
