package com.golmok.application.service;

import com.golmok.application.port.in.ApproveExpenseUseCase;
import com.golmok.application.port.in.RequestExpenseUseCase;
import com.golmok.application.port.out.ExpenseApprovalRepositoryPort;
import com.golmok.domain.exception.ResourceNotFoundException;
import com.golmok.domain.model.ExpenseApprovalRequest;
import com.golmok.domain.model.JournalEntry;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExpenseApprovalService implements RequestExpenseUseCase, ApproveExpenseUseCase {

  private final ExpenseApprovalRepositoryPort expenseApprovalRepositoryPort;
  private final LedgerWriter ledgerWriter;
  private final AlleyGuard alleyGuard;
  private final Clock clock;

  @Override
  @Transactional
  public ExpenseApprovalRequest requestExpense(RequestExpenseCommand command) {
    alleyGuard.requireExists(command.alleyId());
    ExpenseApprovalRequest request =
        ExpenseApprovalRequest.draft(
            command.alleyId(),
            command.expenseAccount(),
            command.amount(),
            command.memo(),
            command.evidenceHash(),
            command.drafterId(),
            clock.instant());
    return expenseApprovalRepositoryPort.save(request);
  }

  @Override
  @Transactional
  public ExpenseApproval approve(long requestId, String approverId) {
    ExpenseApprovalRequest request = loadForUpdate(requestId);
    JournalEntry entry = ledgerWriter.append(now -> request.approve(approverId, now));
    request.linkJournal(entry.getSeq());
    return new ExpenseApproval(expenseApprovalRepositoryPort.save(request), entry);
  }

  @Override
  @Transactional
  public ExpenseApprovalRequest reject(long requestId, String approverId, String reason) {
    ExpenseApprovalRequest request = loadForUpdate(requestId);
    request.reject(approverId, reason, clock.instant());
    return expenseApprovalRepositoryPort.save(request);
  }

  private ExpenseApprovalRequest loadForUpdate(long requestId) {
    return expenseApprovalRepositoryPort
        .findByIdForUpdate(requestId)
        .orElseThrow(() -> new ResourceNotFoundException("지출 기안을 찾을 수 없습니다: " + requestId));
  }
}
