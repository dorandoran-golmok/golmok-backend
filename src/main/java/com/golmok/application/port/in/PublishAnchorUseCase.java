package com.golmok.application.port.in;

import com.golmok.domain.model.ChainAnchor;
import java.time.LocalDate;
import java.util.Optional;

public interface PublishAnchorUseCase {

  boolean publish(ChainAnchor anchor);

  RetryResult retryUnpublished();

  Optional<String> fileUrl(LocalDate anchorDate);

  record RetryResult(int attempted, int published) {}
}
