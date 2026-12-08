package com.golmok.application.port.in;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.ApprovalRequest;
import com.golmok.domain.model.Money;
import java.time.LocalDate;

public interface RequestExpenseUseCase {

  ApprovalRequest requestExpense(RequestExpenseCommand command);

  record RequestExpenseCommand(
      long alleyId,
      Account expenseAccount,
      Money amount,
      String memo,
      String evidenceHash,
      LocalDate transactedOn,
      String drafterId) {}
}
