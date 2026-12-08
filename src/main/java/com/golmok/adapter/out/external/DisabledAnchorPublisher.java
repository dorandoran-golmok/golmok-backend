package com.golmok.adapter.out.external;

import com.golmok.application.port.out.AnchorPublisherPort;
import com.golmok.domain.model.ChainAnchor;
import java.time.LocalDate;
import java.util.Optional;

class DisabledAnchorPublisher implements AnchorPublisherPort {

  @Override
  public boolean enabled() {
    return false;
  }

  @Override
  public PublishResult publish(ChainAnchor anchor) {
    return PublishResult.failed("disabled");
  }

  @Override
  public Optional<String> fileUrl(LocalDate anchorDate) {
    return Optional.empty();
  }
}
