package com.golmok.application.port.out;

import com.golmok.domain.model.ChainAnchor;

public interface AnchorPublisherPort {

  void publish(ChainAnchor anchor);
}
