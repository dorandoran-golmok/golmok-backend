package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.in.RecordDepositUseCase;
import com.golmok.application.port.in.RecordDepositUseCase.RecordDepositCommand;
import com.golmok.application.port.out.ChainTailPort;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.Money;
import com.golmok.domain.service.ChainVerification;
import com.golmok.domain.service.ChainVerifier;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class FundLedgerConcurrencyTest extends IntegrationTestSupport {

  private static final int THREADS = 20;

  @Autowired RecordDepositUseCase recordDepositUseCase;
  @Autowired JournalEntryRepositoryPort journalEntryRepositoryPort;
  @Autowired ChainTailPort chainTailPort;
  @Autowired ChainVerifier chainVerifier;

  @BeforeEach
  void setUp() {
    LedgerTestCleaner.reset(ownerJdbc());
  }

  @Test
  @DisplayName("20개 스레드가 동시에 입금해도 seq가 1..20으로 빈 번호 없이 이어지고 체인이 검증된다")
  void concurrentDeposits() throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(THREADS);
    CountDownLatch ready = new CountDownLatch(THREADS);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<JournalEntry>> futures = new ArrayList<>();
    try {
      for (int i = 0; i < THREADS; i++) {
        long alleyId = i % 2 == 0 ? 1L : 2L;
        long amount = 10_000L + i;
        futures.add(
            executor.submit(
                () -> {
                  ready.countDown();
                  start.await();
                  return recordDepositUseCase.recordDeposit(
                      new RecordDepositCommand(
                          alleyId,
                          Account.MERCHANT_CONTRIBUTION,
                          Money.won(amount),
                          "동시 입금",
                          null,
                          null,
                          "council-01"));
                }));
      }
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      start.countDown();
      for (Future<JournalEntry> future : futures) {
        future.get(30, TimeUnit.SECONDS);
      }
    } finally {
      executor.shutdownNow();
    }

    List<JournalEntry> entries = journalEntryRepositoryPort.findAllUpToSeq(Long.MAX_VALUE);
    assertThat(entries).extracting(JournalEntry::getSeq)
        .containsExactlyElementsOf(LongStream.rangeClosed(1, THREADS).boxed().toList());

    ChainVerification verification = chainVerifier.verify(entries, THREADS);
    assertThat(verification.intact()).isTrue();
    assertThat(chainTailPort.read().lastSeq()).isEqualTo(THREADS);
    assertThat(chainTailPort.read().lastHash()).isEqualTo(entries.get(THREADS - 1).getHash());
  }
}
