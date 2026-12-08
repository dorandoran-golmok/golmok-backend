package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.in.ApproveExpenseUseCase.ExpenseApproval;

public record ExpenseApprovalResponse(ExpenseRequestResponse request, JournalEntryResponse entry) {

  public static ExpenseApprovalResponse from(ExpenseApproval approval) {
    return new ExpenseApprovalResponse(
        ExpenseRequestResponse.from(approval.request()), JournalEntryResponse.from(approval.entry()));
  }
}
