package com.golmok.adapter.in.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.golmok.application.port.in.RecordAnchorUseCase;
import com.golmok.application.port.in.RecordDepositUseCase;
import com.golmok.application.port.in.RecordDepositUseCase.RecordDepositCommand;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.ChainAnchor;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.Money;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
import java.time.LocalDate;
import java.time.ZoneId;
import net.javacrumbs.shedlock.core.LockProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.test.web.servlet.MockMvc;

class ChainAnchorSchedulerTest extends IntegrationTestSupport {

  private static final LocalDate TODAY_KST = LocalDate.now(ZoneId.of("Asia/Seoul"));

  @Autowired ChainAnchorScheduler chainAnchorScheduler;
  @Autowired RecordAnchorUseCase recordAnchorUseCase;
  @Autowired RecordDepositUseCase recordDepositUseCase;
  @Autowired JdbcTemplate jdbcTemplate;
  @Autowired StringRedisTemplate redisTemplate;
  @Autowired MockMvc mockMvc;
  @Autowired LockProvider lockProvider;

  @BeforeEach
  void setUp() {
    LedgerTestCleaner.reset(ownerJdbc());
    redisTemplate.execute(
        (RedisCallback<Object>)
            connection -> {
              connection.serverCommands().flushAll();
              return null;
            });
  }

  private JournalEntry deposit(long amount) {
    return recordDepositUseCase.recordDeposit(
        new RecordDepositCommand(
            1L, Account.SEOUL_MATCHING, Money.won(amount), null, null, null, "council-01"));
  }

  private long anchorCount() {
    return jdbcTemplate.queryForObject("SELECT count(*) FROM chain_anchor", Long.class);
  }

  @Test
  @DisplayName("스케줄러는 체인 끝 seq와 hash를 KST 날짜로 저장하고, 잠금 시간 안의 재실행은 건너뛴다")
  void schedulerRecordsAnchorOnceUnderLock() throws Exception {
    JournalEntry last = deposit(1_000);

    chainAnchorScheduler.anchorDaily();
    deposit(2_000);
    chainAnchorScheduler.anchorDaily();

    assertThat(anchorCount()).isEqualTo(1L);
    mockMvc
        .perform(get("/api/public/anchors"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].anchorDate").value(TODAY_KST.toString()))
        .andExpect(jsonPath("$.items[0].lastSeq").value(1))
        .andExpect(jsonPath("$.items[0].lastHash").value(last.getHash()));
  }

  @Test
  @DisplayName("같은 날짜로 다시 기록해도 처음 앵커를 유지한다")
  void anchorIsOncePerDate() {
    JournalEntry first = deposit(1_000);
    ChainAnchor anchor = recordAnchorUseCase.recordAnchor(TODAY_KST);
    deposit(2_000);

    ChainAnchor again = recordAnchorUseCase.recordAnchor(TODAY_KST);

    assertThat(anchor.lastSeq()).isEqualTo(first.getSeq());
    assertThat(again.lastSeq()).isEqualTo(first.getSeq());
    assertThat(again.lastHash()).isEqualTo(first.getHash());
    assertThat(anchorCount()).isEqualTo(1L);
  }

  @Test
  @DisplayName("스케줄은 매일 00:40 KST이고 ShedLock 잠금 제공자는 Redis다")
  void scheduleAndLock() throws Exception {
    Scheduled scheduled =
        ChainAnchorScheduler.class.getMethod("anchorDaily").getAnnotation(Scheduled.class);

    assertThat(scheduled.cron()).isEqualTo("0 40 0 * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
    assertThat(lockProvider.getClass().getSimpleName()).isEqualTo("RedisLockProvider");
  }
}
