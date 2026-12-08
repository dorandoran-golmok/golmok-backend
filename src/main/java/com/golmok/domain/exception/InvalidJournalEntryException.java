package com.golmok.domain.exception;

public class InvalidJournalEntryException extends DomainException {

  public InvalidJournalEntryException(String message) {
    super("INVALID_JOURNAL_ENTRY", message);
  }
}
