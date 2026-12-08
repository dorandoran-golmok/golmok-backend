package com.golmok.support;

import org.springframework.jdbc.core.JdbcTemplate;

public final class LedgerTestCleaner {

  private LedgerTestCleaner() {}

  public static void reset(JdbcTemplate jdbcTemplate) {
    jdbcTemplate.execute("ALTER TABLE journal_entry DISABLE TRIGGER USER");
    jdbcTemplate.execute("ALTER TABLE ledger_line DISABLE TRIGGER USER");
    try {
      jdbcTemplate.execute(
          "TRUNCATE ledger_line, expense_approval_request, journal_entry, chain_anchor RESTART IDENTITY");
      jdbcTemplate.update(
          "UPDATE chain_tail SET last_seq = 0, last_hash = ?, updated_at = now() WHERE id = 1",
          "0".repeat(64));
    } finally {
      jdbcTemplate.execute("ALTER TABLE journal_entry ENABLE TRIGGER USER");
      jdbcTemplate.execute("ALTER TABLE ledger_line ENABLE TRIGGER USER");
    }
  }
}
