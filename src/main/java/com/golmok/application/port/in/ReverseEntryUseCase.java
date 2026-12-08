package com.golmok.application.port.in;

import com.golmok.domain.model.JournalEntry;

public interface ReverseEntryUseCase {

  JournalEntry reverse(long seq, String memo);
}
