package com.golmok.adapter.out.external;

import com.golmok.domain.model.ChainAnchor;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

final class AnchorFile {

  static final DateTimeFormatter ANCHORED_AT =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'").withZone(ZoneOffset.UTC);

  private AnchorFile() {}

  static String path(LocalDate anchorDate) {
    return "anchors/%04d/%02d/%s.json"
        .formatted(anchorDate.getYear(), anchorDate.getMonthValue(), anchorDate);
  }

  static String content(ChainAnchor anchor) {
    return """
        {
          "anchorDate": "%s",
          "lastSeq": %d,
          "lastHash": "%s",
          "anchoredAt": "%s",
          "specVersion": %d
        }
        """
        .formatted(
            anchor.anchorDate(),
            anchor.lastSeq(),
            anchor.lastHash(),
            ANCHORED_AT.format(anchor.anchoredAt()),
            ChainAnchor.SPEC_VERSION);
  }
}
