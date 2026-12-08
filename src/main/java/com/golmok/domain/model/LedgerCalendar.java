package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidJournalEntryException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class LedgerCalendar {

  public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

  private LedgerCalendar() {}

  public static LocalDate dateOf(Instant instant) {
    return LocalDate.ofInstant(instant, ZONE);
  }

  public static LocalDate requireNotFuture(LocalDate transactedOn, Instant now) {
    if (transactedOn == null) {
      throw new InvalidJournalEntryException("거래일은 필수입니다.");
    }
    if (transactedOn.isAfter(dateOf(now))) {
      throw new InvalidJournalEntryException("거래일은 미래 날짜일 수 없습니다: " + transactedOn);
    }
    return transactedOn;
  }

  public static LocalDate orToday(LocalDate transactedOn, Instant now) {
    return requireNotFuture(transactedOn == null ? dateOf(now) : transactedOn, now);
  }
}
