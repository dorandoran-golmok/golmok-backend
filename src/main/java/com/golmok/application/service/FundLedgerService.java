package com.golmok.application.service;

import com.golmok.application.port.in.RecordDepositUseCase;
import com.golmok.application.port.in.ReverseEntryUseCase;
import com.golmok.application.port.out.ChainTailPort;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.exception.ResourceNotFoundException;
import com.golmok.domain.model.JournalEntry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FundLedgerService implements RecordDepositUseCase, ReverseEntryUseCase {

  private final LedgerWriter ledgerWriter;
  private final AlleyGuard alleyGuard;
  private final ChainTailPort chainTailPort;
  private final JournalEntryRepositoryPort journalEntryRepositoryPort;

  @Override
  @Transactional
  public JournalEntry recordDeposit(RecordDepositCommand command) {
    alleyGuard.requireExists(command.alleyId());
    return ledgerWriter.append(
        now ->
            JournalEntry.deposit(
                command.alleyId(),
                now,
                command.revenueAccount(),
                command.amount(),
                command.memo(),
                command.evidenceHash()));
  }

  @Override
  @Transactional
  public JournalEntry reverse(long seq, String memo) {
    chainTailPort.lockForAppend();
    JournalEntry original =
        journalEntryRepositoryPort
            .findBySeq(seq)
            .orElseThrow(() -> new ResourceNotFoundException("전표를 찾을 수 없습니다: " + seq));
    if (journalEntryRepositoryPort.existsReversalOf(seq)) {
      throw new InvalidReversalException("이미 역분개된 전표입니다: " + seq);
    }
    return ledgerWriter.append(now -> original.reverse(now, memo));
  }
}
