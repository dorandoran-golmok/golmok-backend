package com.golmok.application.port.out;

import com.golmok.domain.model.ChainAnchor;
import java.time.LocalDate;
import java.util.Optional;

public interface ChainAnchorRepositoryPort {

  boolean saveIfAbsent(ChainAnchor anchor);

  Optional<ChainAnchor> findByDate(LocalDate anchorDate);

  PageResult<ChainAnchor> findPage(int page, int size);
}
