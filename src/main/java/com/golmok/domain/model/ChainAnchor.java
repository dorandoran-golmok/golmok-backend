package com.golmok.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record ChainAnchor(
    LocalDate anchorDate, long lastSeq, String lastHash, Instant anchoredAt, Instant publishedAt) {

  public static final int SPEC_VERSION = 1;

  public ChainAnchor {
    anchoredAt = anchoredAt.truncatedTo(ChronoUnit.MICROS);
  }

  public ChainAnchor(LocalDate anchorDate, long lastSeq, String lastHash, Instant anchoredAt) {
    this(anchorDate, lastSeq, lastHash, anchoredAt, null);
  }

  public boolean published() {
    return publishedAt != null;
  }
}
