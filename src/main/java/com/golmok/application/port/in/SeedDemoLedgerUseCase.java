package com.golmok.application.port.in;

public interface SeedDemoLedgerUseCase {

  SeedResult seed();

  record SeedResult(boolean skipped, int deposits, int expenses, int reversals) {}
}
