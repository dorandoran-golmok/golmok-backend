package com.golmok.domain.service;

import com.golmok.domain.model.ChainTail;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.LedgerLine;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

public final class ChainHasher {

  private static final DateTimeFormatter OCCURRED_AT_FORMAT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS'Z'").withZone(ZoneOffset.UTC);
  public static final int SPEC_VERSION = 1;

  private static final String SEPARATOR = "\n";

  public JournalEntry chain(JournalEntry draft, ChainTail tail) {
    long seq = tail.nextSeq();
    String hash = hash(tail.lastHash(), canonical(draft, seq));
    return draft.withChain(seq, tail.lastHash(), hash);
  }

  public String recompute(JournalEntry entry) {
    return hash(entry.getPrevHash(), canonical(entry, entry.getSeq()));
  }

  public String canonical(JournalEntry entry, long seq) {
    StringBuilder sb = new StringBuilder();
    sb.append("v=").append(SPEC_VERSION).append(SEPARATOR);
    sb.append("seq=").append(seq).append(SEPARATOR);
    sb.append("occurredAt=").append(OCCURRED_AT_FORMAT.format(entry.getOccurredAt())).append(SEPARATOR);
    sb.append("transactedOn=").append(entry.getTransactedOn()).append(SEPARATOR);
    sb.append("alleyId=").append(entry.getAlleyId()).append(SEPARATOR);
    for (LedgerLine line : entry.getLines()) {
      sb.append("line=")
          .append(line.lineNo())
          .append('|')
          .append(line.account().code())
          .append('|')
          .append(line.side().name())
          .append('|')
          .append(line.amount().value())
          .append(SEPARATOR);
    }
    sb.append("memo=").append(nullToEmpty(entry.getMemo())).append(SEPARATOR);
    sb.append("evidenceHash=").append(nullToEmpty(entry.getEvidenceHash())).append(SEPARATOR);
    sb.append("reversalOf=")
        .append(entry.getReversalOf() == null ? "" : entry.getReversalOf().toString())
        .append(SEPARATOR);
    sb.append("recordedBy=").append(entry.getRecordedBy()).append(SEPARATOR);
    sb.append("approvedBy=").append(nullToEmpty(entry.getApprovedBy()));
    return sb.toString();
  }

  public String hash(String prevHash, String canonical) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] bytes = digest.digest((prevHash + SEPARATOR + canonical).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(bytes);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
    }
  }

  private static String nullToEmpty(String value) {
    return value == null ? "" : value;
  }
}
