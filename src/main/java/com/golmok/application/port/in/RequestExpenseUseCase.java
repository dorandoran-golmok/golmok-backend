package com.golmok.application.port.in;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.ExpenseApprovalRequest;
import com.golmok.domain.model.Money;

public interface RequestExpenseUseCase {

  ExpenseApprovalRequest requestExpense(RequestExpenseCommand command);

  record RequestExpenseCommand(
      long alleyId,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      String drafterId) {}
}
