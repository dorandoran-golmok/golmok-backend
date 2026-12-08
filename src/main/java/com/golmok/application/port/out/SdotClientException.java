package com.golmok.application.port.out;

public class SdotClientException extends RuntimeException {

  private final String reason;

  public SdotClientException(String reason, String message) {
    super(message, null, false, false);
    this.reason = reason;
  }

  public String reason() {
    return reason;
  }
}
