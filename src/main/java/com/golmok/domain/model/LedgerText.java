package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidJournalEntryException;
import java.util.regex.Pattern;

public final class LedgerText {

  public static final int MEMO_MAX_LENGTH = 200;
  public static final int ACTOR_MAX_LENGTH = 50;
  public static final String ACTOR = "^[^|\\r\\n]{1,50}$";
  public static final String HEX_64 = "^[0-9a-f]{64}$";

  private static final Pattern HEX_64_PATTERN = Pattern.compile(HEX_64);
  private static final Pattern ACTOR_PATTERN = Pattern.compile(ACTOR);

  private LedgerText() {}

  public static String normalizeMemo(String memo) {
    if (memo == null || memo.isEmpty()) {
      return null;
    }
    if (memo.indexOf('\n') >= 0 || memo.indexOf('\r') >= 0) {
      throw new InvalidJournalEntryException("메모에 줄바꿈을 넣을 수 없습니다.");
    }
    if (memo.length() > MEMO_MAX_LENGTH) {
      throw new InvalidJournalEntryException("메모는 " + MEMO_MAX_LENGTH + "자 이하여야 합니다.");
    }
    return memo;
  }

  public static String normalizeEvidenceHash(String evidenceHash) {
    if (evidenceHash == null || evidenceHash.isEmpty()) {
      return null;
    }
    if (!isHex64(evidenceHash)) {
      throw new InvalidJournalEntryException("증빙 해시는 소문자 hex 64자여야 합니다.");
    }
    return evidenceHash;
  }

  public static String requireActor(String actor, String label) {
    if (actor == null || actor.isBlank() || !ACTOR_PATTERN.matcher(actor).matches()) {
      throw new InvalidJournalEntryException(
          label + "는 1~" + ACTOR_MAX_LENGTH + "자이고 줄바꿈과 '|'를 포함할 수 없습니다.");
    }
    return actor;
  }

  public static boolean isHex64(String value) {
    return value != null && HEX_64_PATTERN.matcher(value).matches();
  }
}
