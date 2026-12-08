package com.golmok.application.port.out;

import com.golmok.domain.model.ChainAnchor;
import java.time.LocalDate;
import java.util.Optional;

public interface AnchorPublisherPort {

  boolean enabled();

  PublishResult publish(ChainAnchor anchor);

  Optional<String> fileUrl(LocalDate anchorDate);

  record PublishResult(boolean published, String errorCode) {

    public static PublishResult ok() {
      return new PublishResult(true, null);
    }

    public static PublishResult failed(String errorCode) {
      return new PublishResult(false, errorCode);
    }
  }
}
