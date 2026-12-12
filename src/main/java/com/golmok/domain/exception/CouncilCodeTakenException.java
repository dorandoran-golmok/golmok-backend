package com.golmok.domain.exception;

public class CouncilCodeTakenException extends DomainException {

  public CouncilCodeTakenException(String message) {
    super("COUNCIL_CODE_TAKEN", message);
  }
}
