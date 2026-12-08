package com.golmok.application.service;

import com.golmok.application.port.in.RecordDepositUseCase;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.LedgerCalendar;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FundLedgerService implements RecordDepositUseCase {

  private final LedgerWriter ledgerWriter;
  private final AlleyGuard alleyGuard;

  @Override
  @Transactional
  public JournalEntry recordDeposit(RecordDepositCommand command) {
    alleyGuard.requireExists(command.alleyId());
    return ledgerWriter.append(
        now ->
            JournalEntry.deposit(
                command.alleyId(),
                now,
                LedgerCalendar.orToday(command.transactedOn(), now),
                command.revenueAccount(),
                command.amount(),
                command.memo(),
                command.evidenceHash(),
                command.recordedBy()));
  }
}
