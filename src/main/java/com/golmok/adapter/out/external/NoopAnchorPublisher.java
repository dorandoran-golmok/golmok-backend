package com.golmok.adapter.out.external;

import com.golmok.application.port.out.AnchorPublisherPort;
import com.golmok.domain.model.ChainAnchor;
import org.springframework.stereotype.Component;

@Component
class NoopAnchorPublisher implements AnchorPublisherPort {

  @Override
  public void publish(ChainAnchor anchor) {}
}
