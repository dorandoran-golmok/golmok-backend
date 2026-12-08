package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.Account;
import com.golmok.domain.model.LedgerText;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ExpenseDraftRequest(
    @NotNull @Positive Long alleyId,
    @NotNull Account account,
    @NotNull @Positive Long amount,
    @Size(max = LedgerText.MEMO_MAX_LENGTH) @Pattern(regexp = "[^\\r\\n]*", message = "메모에 줄바꿈을 넣을 수 없습니다.") String memo,
    @Pattern(regexp = LedgerText.HEX_64, message = "증빙 해시는 소문자 hex 64자여야 합니다.") String evidenceHash,
    LocalDate transactedOn) {}
