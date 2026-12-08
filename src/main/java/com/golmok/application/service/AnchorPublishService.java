package com.golmok.application.service;

import com.golmok.application.port.in.PublishAnchorUseCase;
import com.golmok.application.port.out.AnchorPublisherPort;
import com.golmok.application.port.out.AnchorPublisherPort.PublishResult;
import com.golmok.application.port.out.ChainAnchorRepositoryPort;
import com.golmok.domain.model.ChainAnchor;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnchorPublishService implements PublishAnchorUseCase {

  static final int RETRY_BATCH = 30;
  static final String CONTENT_MISMATCH = "content_mismatch";

  private final AnchorPublisherPort anchorPublisherPort;
  private final ChainAnchorRepositoryPort chainAnchorRepositoryPort;
  private final Clock clock;

  @Override
  public boolean publish(ChainAnchor anchor) {
    if (!anchorPublisherPort.enabled() || anchor.published()) {
      return false;
    }
    PublishResult result;
    try {
      result = anchorPublisherPort.publish(anchor);
    } catch (RuntimeException e) {
      result = PublishResult.failed("client");
    }
    if (result.published()) {
      chainAnchorRepositoryPort.markPublished(anchor.anchorDate(), clock.instant());
      log.info("앵커 발행 완료 date={} seq={}", anchor.anchorDate(), anchor.lastSeq());
      return true;
    }
    chainAnchorRepositoryPort.recordPublishFailure(anchor.anchorDate(), result.errorCode());
    if (CONTENT_MISMATCH.equals(result.errorCode())) {
      log.error(
          "앵커 저장소의 파일 내용이 DB 앵커와 다릅니다. 덮어쓰지 않았습니다. 위변조 여부를 확인하세요. date={}",
          anchor.anchorDate());
    } else {
      log.warn("앵커 발행 실패 date={} reason={}", anchor.anchorDate(), result.errorCode());
    }
    return false;
  }

  @Override
  public Optional<String> fileUrl(LocalDate anchorDate) {
    return anchorPublisherPort.fileUrl(anchorDate);
  }

  @Override
  public RetryResult retryUnpublished() {
    if (!anchorPublisherPort.enabled()) {
      return new RetryResult(0, 0);
    }
    List<ChainAnchor> pending = chainAnchorRepositoryPort.findUnpublished(RETRY_BATCH);
    int published = 0;
    for (ChainAnchor anchor : pending) {
      if (publish(anchor)) {
        published++;
      }
    }
    return new RetryResult(pending.size(), published);
  }
}
