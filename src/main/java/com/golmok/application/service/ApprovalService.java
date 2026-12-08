package com.golmok.application.service;

import com.golmok.application.port.in.DecideApprovalUseCase;
import com.golmok.application.port.in.GetApprovalsUseCase;
import com.golmok.application.port.in.RequestExpenseUseCase;
import com.golmok.application.port.in.RequestReversalUseCase;
import com.golmok.application.port.out.ApprovalRequestRepositoryPort;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.exception.ResourceNotFoundException;
import com.golmok.domain.model.ApprovalRequest;
import com.golmok.domain.model.ApprovalStatus;
import com.golmok.domain.model.ApprovalType;
import com.golmok.domain.model.JournalEntry;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ApprovalService
    implements RequestExpenseUseCase,
        RequestReversalUseCase,
        DecideApprovalUseCase,
        GetApprovalsUseCase {

  private final ApprovalRequestRepositoryPort approvalRequestRepositoryPort;
  private final JournalEntryRepositoryPort journalEntryRepositoryPort;
  private final LedgerWriter ledgerWriter;
  private final AlleyGuard alleyGuard;
  private final Clock clock;

  @Override
  @Transactional
  public ApprovalRequest requestExpense(RequestExpenseCommand command) {
    alleyGuard.requireExists(command.alleyId());
    ApprovalRequest request =
        ApprovalRequest.expense(
            command.alleyId(),
            command.expenseAccount(),
            command.amount(),
            command.memo(),
            command.evidenceHash(),
            command.transactedOn(),
            command.drafterId(),
            clock.instant());
    return approvalRequestRepositoryPort.save(request);
  }

  @Override
  @Transactional
  public ApprovalRequest requestReversal(long targetSeq, String reason, String drafterId) {
    JournalEntry target = loadEntry(targetSeq);
    ensureNotReversed(targetSeq);
    if (approvalRequestRepositoryPort.existsPendingReversal(targetSeq)) {
      throw new InvalidReversalException("이미 승인 대기 중인 역분개 기안이 있습니다: " + targetSeq);
    }
    return approvalRequestRepositoryPort.save(
        ApprovalRequest.reversal(target, reason, drafterId, clock.instant()));
  }

  @Override
  @Transactional
  public ApprovalDecision approve(long requestId, String approverId) {
    ApprovalRequest request = loadForUpdate(requestId);
    JournalEntry entry = ledgerWriter.append(now -> draftOnApproval(request, approverId, now));
    request.linkJournal(entry.getSeq());
    return new ApprovalDecision(approvalRequestRepositoryPort.save(request), entry);
  }

  @Override
  @Transactional
  public ApprovalRequest reject(long requestId, String approverId, String reason) {
    ApprovalRequest request = loadForUpdate(requestId);
    request.reject(approverId, reason, clock.instant());
    return approvalRequestRepositoryPort.save(request);
  }

  @Override
  @Transactional(readOnly = true)
  public PageResult<ApprovalRequest> getApprovals(
      ApprovalStatus status, ApprovalType type, int page, int size) {
    return approvalRequestRepositoryPort.findPage(status, type, page, size);
  }

  private JournalEntry draftOnApproval(ApprovalRequest request, String approverId, Instant now) {
    if (request.getType() == ApprovalType.EXPENSE) {
      return request.approveExpense(approverId, now);
    }
    long targetSeq = request.getTargetSeq();
    ensureNotReversed(targetSeq);
    return request.approveReversal(approverId, now, loadEntry(targetSeq));
  }

  private void ensureNotReversed(long seq) {
    if (journalEntryRepositoryPort.existsReversalOf(seq)) {
      throw new InvalidReversalException("이미 역분개된 전표입니다: " + seq);
    }
  }

  private JournalEntry loadEntry(long seq) {
    return journalEntryRepositoryPort
        .findBySeq(seq)
        .orElseThrow(() -> new ResourceNotFoundException("전표를 찾을 수 없습니다: " + seq));
  }

  private ApprovalRequest loadForUpdate(long requestId) {
    return approvalRequestRepositoryPort
        .findByIdForUpdate(requestId)
        .orElseThrow(() -> new ResourceNotFoundException("결재 기안을 찾을 수 없습니다: " + requestId));
  }
}
