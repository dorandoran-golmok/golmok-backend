package com.golmok.adapter.in.web;

import com.golmok.adapter.in.web.dto.DepositRequest;
import com.golmok.adapter.in.web.dto.ExpenseApprovalResponse;
import com.golmok.adapter.in.web.dto.ExpenseDraftRequest;
import com.golmok.adapter.in.web.dto.ExpenseRequestResponse;
import com.golmok.adapter.in.web.dto.JournalEntryResponse;
import com.golmok.adapter.in.web.dto.RejectExpenseRequest;
import com.golmok.adapter.in.web.dto.ReverseEntryRequest;
import com.golmok.adapter.in.web.idempotency.Idempotent;
import com.golmok.application.port.in.ApproveExpenseUseCase;
import com.golmok.application.port.in.RecordDepositUseCase;
import com.golmok.application.port.in.RecordDepositUseCase.RecordDepositCommand;
import com.golmok.application.port.in.RequestExpenseUseCase;
import com.golmok.application.port.in.RequestExpenseUseCase.RequestExpenseCommand;
import com.golmok.application.port.in.ReverseEntryUseCase;
import com.golmok.domain.model.Money;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/fund")
@RequiredArgsConstructor
public class AdminFundController {

  private final RecordDepositUseCase recordDepositUseCase;
  private final RequestExpenseUseCase requestExpenseUseCase;
  private final ApproveExpenseUseCase approveExpenseUseCase;
  private final ReverseEntryUseCase reverseEntryUseCase;

  @Idempotent
  @PostMapping("/deposits")
  public ResponseEntity<JournalEntryResponse> deposit(@Valid @RequestBody DepositRequest request) {
    RecordDepositCommand command =
        new RecordDepositCommand(
            request.alleyId(),
            request.account(),
            Money.won(request.amount()),
            request.memo(),
            request.evidenceHash());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(JournalEntryResponse.from(recordDepositUseCase.recordDeposit(command)));
  }

  @Idempotent
  @PostMapping("/expenses")
  public ResponseEntity<ExpenseRequestResponse> requestExpense(
      @Valid @RequestBody ExpenseDraftRequest request, Authentication authentication) {
    RequestExpenseCommand command =
        new RequestExpenseCommand(
            request.alleyId(),
            request.account(),
            Money.won(request.amount()),
            request.memo(),
            request.evidenceHash(),
            authentication.getName());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ExpenseRequestResponse.from(requestExpenseUseCase.requestExpense(command)));
  }

  @Idempotent
  @PostMapping("/expenses/{requestId}/approve")
  public ResponseEntity<ExpenseApprovalResponse> approve(
      @PathVariable long requestId, Authentication authentication) {
    return ResponseEntity.ok(
        ExpenseApprovalResponse.from(approveExpenseUseCase.approve(requestId, authentication.getName())));
  }

  @Idempotent
  @PostMapping("/expenses/{requestId}/reject")
  public ResponseEntity<ExpenseRequestResponse> reject(
      @PathVariable long requestId,
      @Valid @RequestBody RejectExpenseRequest request,
      Authentication authentication) {
    return ResponseEntity.ok(
        ExpenseRequestResponse.from(
            approveExpenseUseCase.reject(requestId, authentication.getName(), request.reason())));
  }

  @Idempotent
  @PostMapping("/entries/{seq}/reverse")
  public ResponseEntity<JournalEntryResponse> reverse(
      @PathVariable long seq, @Valid @RequestBody ReverseEntryRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(JournalEntryResponse.from(reverseEntryUseCase.reverse(seq, request.memo())));
  }
}
