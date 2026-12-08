package com.golmok.domain.model;

import java.time.Instant;
import java.time.LocalDate;

public record ChainAnchor(LocalDate anchorDate, long lastSeq, String lastHash, Instant anchoredAt) {}
