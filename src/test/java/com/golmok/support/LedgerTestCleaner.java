package com.golmok.support;

import org.springframework.jdbc.core.JdbcTemplate;

public final class LedgerTestCleaner {

  private LedgerTestCleaner() {}

  public static void reset(JdbcTemplate ownerJdbc) {
    ownerJdbc.execute("ALTER TABLE journal_entry DISABLE TRIGGER USER");
    ownerJdbc.execute("ALTER TABLE ledger_line DISABLE TRIGGER USER");
    try {
      ownerJdbc.execute(
          "TRUNCATE ledger_line, approval_request, journal_entry, chain_anchor RESTART IDENTITY");
      ownerJdbc.update(
          "UPDATE chain_tail SET last_seq = 0, last_hash = ?, updated_at = now() WHERE id = 1",
          "0".repeat(64));
    } finally {
      ownerJdbc.execute("ALTER TABLE journal_entry ENABLE TRIGGER USER");
      ownerJdbc.execute("ALTER TABLE ledger_line ENABLE TRIGGER USER");
    }
  }
}
