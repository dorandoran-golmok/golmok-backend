package com.golmok.application.port.in;

import java.time.LocalDateTime;
import java.util.List;

public interface CollectNoiseUseCase {

  CollectionResult collectRecent();

  CollectionResult collectHours(List<LocalDateTime> sensingHours);

  CollectionResult collectDay(int daysAgo);

  record CollectionResult(
      int hours, int failedHours, int fetchedRows, int savedRows, long droppedRows) {}
}
