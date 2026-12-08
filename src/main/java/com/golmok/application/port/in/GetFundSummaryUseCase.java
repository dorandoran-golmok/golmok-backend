package com.golmok.application.port.in;

import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.AccountTotal;
import com.golmok.domain.model.JournalEntry;
import java.util.List;

public interface GetFundSummaryUseCase {

  FundSummary getSummary(long alleyId);

  PageResult<JournalEntry> getEntries(long alleyId, int page, int size);

  record FundSummary(long alleyId, long balance, List<AccountTotal> accounts) {}
}
