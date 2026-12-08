package com.golmok.application.port.out;

import com.golmok.domain.model.ChainAnchor;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ChainAnchorRepositoryPort {

  boolean saveIfAbsent(ChainAnchor anchor);

  Optional<ChainAnchor> findByDate(LocalDate anchorDate);

  PageResult<ChainAnchor> findPage(int page, int size);

  List<ChainAnchor> findUnpublished(int limit);

  void markPublished(LocalDate anchorDate, Instant publishedAt);

  void recordPublishFailure(LocalDate anchorDate, String errorCode);
}
