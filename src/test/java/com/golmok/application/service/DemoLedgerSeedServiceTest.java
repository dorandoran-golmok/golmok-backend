package com.golmok.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.golmok.adapter.in.cli.DemoSeedRunner;
import com.golmok.application.port.in.SeedDemoLedgerUseCase;
import com.golmok.application.port.in.SeedDemoLedgerUseCase.SeedResult;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.service.ChainHasher;
import com.golmok.domain.service.ChainVerifier;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.servlet.MockMvc;

class DemoLedgerSeedServiceTest extends IntegrationTestSupport {

  @Autowired SeedDemoLedgerUseCase seedDemoLedgerUseCase;
  @Autowired JournalEntryRepositoryPort journalEntryRepositoryPort;
  @Autowired ChainHasher chainHasher;
  @Autowired MockMvc mockMvc;

  private final JdbcTemplate ownerJdbc = ownerJdbc();

  @BeforeEach
  void setUp() {
    LedgerTestCleaner.reset(ownerJdbc);
  }

  @Test
  @DisplayName("빈 장부에 유스케이스로 전표를 넣어 해시체인이 끝까지 검증되고, 두 번째 실행은 건너뛴다")
  void seedsValidChainOnce() throws Exception {
    SeedResult result = seedDemoLedgerUseCase.seed();

    assertThat(result.skipped()).isFalse();
    assertThat(result.deposits()).isPositive();
    assertThat(result.reversals()).isEqualTo(1);
    long total = result.deposits() + result.expenses() + result.reversals();
    assertThat(ownerJdbc.queryForObject("SELECT count(*) FROM journal_entry", Long.class))
        .isEqualTo(total);

    List<JournalEntry> entries = journalEntryRepositoryPort.findAllUpToSeq(total);
    assertThat(new ChainVerifier(chainHasher).verify(entries, total).intact()).isTrue();

    List<Map<String, Object>> approvers =
        ownerJdbc.queryForList(
            "SELECT DISTINCT recorded_by, approved_by FROM journal_entry "
                + "WHERE approved_by IS NOT NULL AND reversal_of IS NULL");
    assertThat(approvers)
        .containsExactly(Map.of("recorded_by", "council-01", "approved_by", "council-02"));
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT count(*) FROM journal_entry WHERE memo LIKE '%데모%'", Long.class))
        .isZero();
    assertThat(
            ownerJdbc.queryForObject(
                "SELECT min(transacted_on)::text FROM journal_entry", String.class))
        .isEqualTo("2026-09-03");

    assertThat(seedDemoLedgerUseCase.seed().skipped()).isTrue();
    assertThat(ownerJdbc.queryForObject("SELECT count(*) FROM journal_entry", Long.class))
        .isEqualTo(total);

    mockMvc
        .perform(get("/api/public/alleys/1/fund/summary"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.balance").isNumber())
        .andExpect(jsonPath("$.period.expenseReversal").value(1_800_000))
        .andExpect(jsonPath("$.demoData").value(false));
  }

  @Test
  @DisplayName("prod 프로필과 함께 켜면 기동에 실패한다")
  void refusesProdProfile() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("prod", "demo");

    assertThatThrownBy(() -> new DemoSeedRunner(seedDemoLedgerUseCase, environment))
        .isInstanceOf(IllegalStateException.class);
  }
}
