package com.golmok.application.port.in;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.Money;
import java.time.LocalDate;

public interface RecordDepositUseCase {

  JournalEntry recordDeposit(RecordDepositCommand command);

  record RecordDepositCommand(
      long alleyId,
      Account revenueAccount,
      Money amount,
      String memo,
      String evidenceHash,
      LocalDate transactedOn,
      String recordedBy) {}
}
