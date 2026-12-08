package com.golmok.domain.model;

import com.golmok.domain.exception.InvalidReceiptNumberException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record ReceiptNumber(long seq, String hashPrefix) {

  private static final Pattern FORMAT = Pattern.compile("^R-([1-9][0-9]{0,17})-([0-9a-f]{8})$");
  private static final int PREFIX_LENGTH = 8;

  public static ReceiptNumber parse(String value) {
    if (value == null) {
      throw new InvalidReceiptNumberException("영수증 번호가 비어 있습니다.");
    }
    Matcher matcher = FORMAT.matcher(value);
    if (!matcher.matches()) {
      throw new InvalidReceiptNumberException("영수증 번호 형식은 R-{순번}-{해시 앞 8자}입니다.");
    }
    return new ReceiptNumber(Long.parseLong(matcher.group(1)), matcher.group(2));
  }

  public static ReceiptNumber of(long seq, String hash) {
    if (!LedgerText.isHex64(hash)) {
      throw new InvalidReceiptNumberException("해시 형식이 올바르지 않습니다.");
    }
    return new ReceiptNumber(seq, hash.substring(0, PREFIX_LENGTH));
  }

  public boolean matchesHash(String hash) {
    return hash != null && hash.startsWith(hashPrefix);
  }

  public String value() {
    return "R-" + seq + "-" + hashPrefix;
  }

  @Override
  public String toString() {
    return value();
  }
}
