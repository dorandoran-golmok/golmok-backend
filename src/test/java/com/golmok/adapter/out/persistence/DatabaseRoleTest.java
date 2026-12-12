package com.golmok.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.application.port.in.RecordDepositUseCase;
import com.golmok.application.port.in.RecordDepositUseCase.RecordDepositCommand;
import com.golmok.domain.model.Account;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.Money;
import com.golmok.support.IntegrationTestSupport;
import com.golmok.support.LedgerTestCleaner;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

class DatabaseRoleTest extends IntegrationTestSupport {

  @Autowired RecordDepositUseCase recordDepositUseCase;
  @Autowired DataSource dataSource;

  private final JdbcTemplate appJdbc = new JdbcTemplate(appDataSource());

  @BeforeEach
  void setUp() {
    LedgerTestCleaner.reset(ownerJdbc());
  }

  @Test
  @DisplayName("애플리케이션은 golmok_app 계정으로 접속해 입금을 기록한다")
  void applicationRunsAsAppRole() {
    JournalEntry entry =
        recordDepositUseCase.recordDeposit(
            new RecordDepositCommand(
                1L, Account.MERCHANT_CONTRIBUTION, Money.won(10_000), null, null, null, "council-01"));

    assertThat(entry.getSeq()).isEqualTo(1L);
    assertThat(new JdbcTemplate(dataSource).queryForObject("SELECT current_user", String.class))
        .isEqualTo(APP_USER);
  }

  @Test
  @DisplayName("golmok_app은 장부를 UPDATE·DELETE하거나 트리거를 끌 수 없다")
  void appRoleCannotMutateLedger() {
    recordDepositUseCase.recordDeposit(
        new RecordDepositCommand(
            1L, Account.MERCHANT_CONTRIBUTION, Money.won(10_000), null, null, null, "council-01"));

    assertThatThrownBy(() -> appJdbc.update("UPDATE journal_entry SET memo = '변조' WHERE seq = 1"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThatThrownBy(() -> appJdbc.update("DELETE FROM ledger_line"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThatThrownBy(() -> appJdbc.execute("ALTER TABLE journal_entry DISABLE TRIGGER ALL"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("must be owner");
    assertThatThrownBy(() -> appJdbc.execute("TRUNCATE journal_entry CASCADE"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThat(appJdbc.queryForObject("SELECT count(*) FROM journal_entry", Long.class))
        .isEqualTo(1L);
  }

  @Test
  @DisplayName("golmok_app은 앵커의 발행 상태만 고칠 수 있고 해시와 seq는 고칠 수 없다")
  void appRoleCanOnlyUpdateAnchorPublication() {
    ownerJdbc()
        .update(
            "INSERT INTO chain_anchor (anchor_date, last_seq, last_hash, anchored_at) "
                + "VALUES ('2026-12-01', 0, ?, now())",
            "0".repeat(64));

    appJdbc.update(
        "UPDATE chain_anchor SET published_at = now(), publish_attempts = publish_attempts + 1 "
            + "WHERE anchor_date = '2026-12-01'");

    assertThatThrownBy(
            () ->
                appJdbc.update(
                    "UPDATE chain_anchor SET last_hash = ? WHERE anchor_date = '2026-12-01'",
                    "f".repeat(64)))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThatThrownBy(() -> appJdbc.update("DELETE FROM chain_anchor"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThat(
            appJdbc.queryForObject(
                "SELECT publish_attempts FROM chain_anchor WHERE anchor_date = '2026-12-01'",
                Integer.class))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("golmok_app은 협의체 위원의 공개 코드와 이름을 고치거나 지울 수 없다")
  void appRoleCannotRewriteCouncilCode() {
    Long memberId = appJdbc.queryForObject("INSERT INTO member (role) VALUES ('COUNCIL') RETURNING id", Long.class);
    appJdbc.update(
        "INSERT INTO council_member (member_id, public_code, display_name) VALUES (?, 'role-test-01', '역할 시험')",
        memberId);

    appJdbc.update("UPDATE council_member SET active = false WHERE public_code = 'role-test-01'");

    assertThatThrownBy(
            () -> appJdbc.update("UPDATE council_member SET public_code = 'role-test-02' WHERE public_code = 'role-test-01'"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThatThrownBy(
            () -> appJdbc.update("UPDATE council_member SET display_name = '변경' WHERE public_code = 'role-test-01'"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThatThrownBy(() -> appJdbc.update("DELETE FROM council_member"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
    assertThatThrownBy(() -> appJdbc.update("DELETE FROM member"))
        .isInstanceOf(DataAccessException.class)
        .rootCause()
        .hasMessageContaining("permission denied");
  }
}
