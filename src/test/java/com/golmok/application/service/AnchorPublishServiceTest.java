package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.golmok.adapter.in.scheduler.AnchorPublishScheduler;
import com.golmok.application.port.in.PublishAnchorUseCase;
import com.golmok.application.port.in.RecordAnchorUseCase;
import com.golmok.application.port.out.AnchorPublisherPort;
import com.golmok.application.port.out.AnchorPublisherPort.PublishResult;
import com.golmok.domain.model.ChainAnchor;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class AnchorPublishServiceTest extends IntegrationTestSupport {

  private static final LocalDate DAY1 = LocalDate.of(2026, 12, 1);
  private static final LocalDate DAY2 = LocalDate.of(2026, 12, 2);
  private static final String URL = "https://example.test/anchors/";

  @MockitoBean AnchorPublisherPort anchorPublisherPort;
  @Autowired RecordAnchorUseCase recordAnchorUseCase;
  @Autowired PublishAnchorUseCase publishAnchorUseCase;
  @Autowired MockMvc mockMvc;

  private final JdbcTemplate ownerJdbc = ownerJdbc();

  @BeforeEach
  void setUp() {
    LedgerTestCleaner.reset(ownerJdbc);
    given(anchorPublisherPort.enabled()).willReturn(true);
    given(anchorPublisherPort.fileUrl(any()))
        .willAnswer(invocation -> Optional.of(URL + invocation.getArgument(0)));
  }

  private Map<String, Object> row(LocalDate date) {
    return ownerJdbc.queryForMap(
        "SELECT published_at, publish_attempts, last_publish_error FROM chain_anchor "
            + "WHERE anchor_date = ?",
        date);
  }

  @Test
  @DisplayName("앵커는 DB 커밋 뒤 트랜잭션 밖에서 발행하고 성공하면 발행 시각을 남긴다")
  void publishesOutsideTransaction() {
    boolean[] inTransaction = {true};
    given(anchorPublisherPort.publish(any()))
        .willAnswer(
            invocation -> {
              inTransaction[0] = TransactionSynchronizationManager.isActualTransactionActive();
              assertThat(
                      ownerJdbc.queryForObject(
                          "SELECT count(*) FROM chain_anchor WHERE anchor_date = ?",
                          Long.class,
                          DAY1))
                  .isEqualTo(1L);
              return PublishResult.ok();
            });

    ChainAnchor anchor = recordAnchorUseCase.recordAnchor(DAY1);

    assertThat(inTransaction[0]).isFalse();
    assertThat(anchor.publishedAt()).isNotNull();
    assertThat(row(DAY1)).containsEntry("publish_attempts", 1).containsEntry("last_publish_error", null);
  }

  @Test
  @DisplayName("발행이 실패해도 앵커는 남고, 재시도 스케줄이 오래된 순으로 다시 발행한다")
  void failureIsRetriedOldestFirst() throws Exception {
    given(anchorPublisherPort.publish(any())).willReturn(PublishResult.failed("http_503"));
    recordAnchorUseCase.recordAnchor(DAY2);
    recordAnchorUseCase.recordAnchor(DAY1);

    assertThat(row(DAY1))
        .containsEntry("published_at", null)
        .containsEntry("publish_attempts", 1)
        .containsEntry("last_publish_error", "http_503");
    mockMvc
        .perform(get("/api/public/anchors"))
        .andExpect(jsonPath("$.items[1].anchorDate").value(DAY1.toString()))
        .andExpect(jsonPath("$.items[1].publishedAt").doesNotExist())
        .andExpect(jsonPath("$.items[1].fileUrl").doesNotExist());

    given(anchorPublisherPort.publish(any())).willReturn(PublishResult.ok());
    var result = publishAnchorUseCase.retryUnpublished();

    assertThat(result).isEqualTo(new PublishAnchorUseCase.RetryResult(2, 2));
    var order = org.mockito.ArgumentCaptor.forClass(ChainAnchor.class);
    verify(anchorPublisherPort, org.mockito.Mockito.times(4)).publish(order.capture());
    assertThat(order.getAllValues().subList(2, 4))
        .extracting(ChainAnchor::anchorDate)
        .containsExactly(DAY1, DAY2);
    assertThat(row(DAY1)).containsEntry("publish_attempts", 2).containsEntry("last_publish_error", null);
    mockMvc
        .perform(get("/api/public/anchors"))
        .andExpect(jsonPath("$.items[1].publishedAt").exists())
        .andExpect(jsonPath("$.items[1].fileUrl").value(URL + DAY1));
  }

  @Test
  @DisplayName("저장소 내용이 다르면 발행 완료로 치지 않고 오류 코드만 남긴다")
  void contentMismatchStaysUnpublished() {
    given(anchorPublisherPort.publish(any()))
        .willReturn(PublishResult.failed(AnchorPublishService.CONTENT_MISMATCH));

    recordAnchorUseCase.recordAnchor(DAY1);
    publishAnchorUseCase.retryUnpublished();

    assertThat(row(DAY1))
        .containsEntry("published_at", null)
        .containsEntry("publish_attempts", 2)
        .containsEntry("last_publish_error", "content_mismatch");
  }

  @Test
  @DisplayName("발행이 꺼져 있으면 시도하지 않는다")
  void disabledPublisherIsSkipped() {
    given(anchorPublisherPort.enabled()).willReturn(false);

    recordAnchorUseCase.recordAnchor(DAY1);

    verify(anchorPublisherPort, never()).publish(any());
    assertThat(row(DAY1)).containsEntry("publish_attempts", 0);
    assertThat(publishAnchorUseCase.retryUnpublished().attempted()).isZero();
  }

  @Test
  @DisplayName("재시도 스케줄은 매시 10분 KST이다")
  void retrySchedule() throws Exception {
    Scheduled scheduled =
        AnchorPublishScheduler.class.getMethod("retryUnpublished").getAnnotation(Scheduled.class);

    assertThat(scheduled.cron()).isEqualTo("0 10 * * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
  }
}
