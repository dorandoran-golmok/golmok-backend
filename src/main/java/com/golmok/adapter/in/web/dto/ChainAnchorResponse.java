package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.ChainAnchor;
import java.time.Instant;
import java.time.LocalDate;

public record ChainAnchorResponse(LocalDate anchorDate, long lastSeq, String lastHash, Instant anchoredAt) {

  public static ChainAnchorResponse from(ChainAnchor anchor) {
    return new ChainAnchorResponse(
        anchor.anchorDate(), anchor.lastSeq(), anchor.lastHash(), anchor.anchoredAt());
  }
}
