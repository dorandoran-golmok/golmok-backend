package com.golmok.application.port.in;

import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.ChainAnchor;
import java.time.LocalDate;

public interface RecordAnchorUseCase {

  ChainAnchor recordAnchor(LocalDate anchorDate);

  PageResult<ChainAnchor> getAnchors(int page, int size);
}
