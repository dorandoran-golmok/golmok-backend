package com.golmok.domain.exception;

public class UnbalancedJournalEntryException extends DomainException {

  public UnbalancedJournalEntryException(String message) {
    super("UNBALANCED_JOURNAL_ENTRY", message);
  }
}
