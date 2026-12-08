package com.golmok.adapter.in.web;

import com.golmok.adapter.in.web.dto.ApprovalDecisionResponse;
import com.golmok.adapter.in.web.dto.ApprovalRequestResponse;
import com.golmok.adapter.in.web.dto.DepositRequest;
import com.golmok.adapter.in.web.dto.ExpenseDraftRequest;
import com.golmok.adapter.in.web.dto.JournalEntryResponse;
import com.golmok.adapter.in.web.dto.PageResponse;
import com.golmok.adapter.in.web.dto.RejectApprovalRequest;
import com.golmok.adapter.in.web.dto.ReversalDraftRequest;
import com.golmok.adapter.in.web.idempotency.Idempotent;
import com.golmok.application.port.in.DecideApprovalUseCase;
import com.golmok.application.port.in.GetApprovalsUseCase;
import com.golmok.application.port.in.RecordDepositUseCase;
import com.golmok.application.port.in.RecordDepositUseCase.RecordDepositCommand;
import com.golmok.application.port.in.RequestExpenseUseCase;
import com.golmok.application.port.in.RequestExpenseUseCase.RequestExpenseCommand;
import com.golmok.application.port.in.RequestReversalUseCase;
import com.golmok.domain.model.ApprovalStatus;
import com.golmok.domain.model.ApprovalType;
import com.golmok.domain.model.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/fund")
@RequiredArgsConstructor
public class AdminFundController {

  private final RecordDepositUseCase recordDepositUseCase;
  private final RequestExpenseUseCase requestExpenseUseCase;
  private final RequestReversalUseCase requestReversalUseCase;
  private final DecideApprovalUseCase decideApprovalUseCase;
  private final GetApprovalsUseCase getApprovalsUseCase;

  @Idempotent
  @PostMapping("/deposits")
  public ResponseEntity<JournalEntryResponse> deposit(
      @Valid @RequestBody DepositRequest request, Authentication authentication) {
    RecordDepositCommand command =
        new RecordDepositCommand(
            request.alleyId(),
            request.account(),
            Money.won(request.amount()),
            request.memo(),
            request.evidenceHash(),
            request.transactedOn(),
            authentication.getName());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(JournalEntryResponse.from(recordDepositUseCase.recordDeposit(command)));
  }

  @Idempotent
  @PostMapping("/expenses")
  public ResponseEntity<ApprovalRequestResponse> requestExpense(
      @Valid @RequestBody ExpenseDraftRequest request, Authentication authentication) {
    RequestExpenseCommand command =
        new RequestExpenseCommand(
            request.alleyId(),
            request.account(),
            Money.won(request.amount()),
            request.memo(),
            request.evidenceHash(),
            request.transactedOn(),
            authentication.getName());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApprovalRequestResponse.from(requestExpenseUseCase.requestExpense(command)));
  }

  @Idempotent
  @PostMapping("/entries/{seq}/reversals")
  public ResponseEntity<ApprovalRequestResponse> requestReversal(
      @PathVariable long seq,
      @Valid @RequestBody ReversalDraftRequest request,
      Authentication authentication) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            ApprovalRequestResponse.from(
                requestReversalUseCase.requestReversal(
                    seq, request.reason(), authentication.getName())));
  }

  @GetMapping("/approvals")
  public PageResponse<ApprovalRequestResponse> approvals(
      @RequestParam(defaultValue = "PENDING") ApprovalStatus status,
      @RequestParam(required = false) ApprovalType type,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return PageResponse.from(
        getApprovalsUseCase.getApprovals(status, type, page, size), ApprovalRequestResponse::from);
  }

  @Idempotent
  @PostMapping("/approvals/{requestId}/approve")
  public ResponseEntity<ApprovalDecisionResponse> approve(
      @PathVariable long requestId, Authentication authentication) {
    return ResponseEntity.ok(
        ApprovalDecisionResponse.from(
            decideApprovalUseCase.approve(requestId, authentication.getName())));
  }

  @Idempotent
  @PostMapping("/approvals/{requestId}/reject")
  public ResponseEntity<ApprovalRequestResponse> reject(
      @PathVariable long requestId,
      @Valid @RequestBody RejectApprovalRequest request,
      Authentication authentication) {
    return ResponseEntity.ok(
        ApprovalRequestResponse.from(
            decideApprovalUseCase.reject(requestId, authentication.getName(), request.reason())));
  }
}
