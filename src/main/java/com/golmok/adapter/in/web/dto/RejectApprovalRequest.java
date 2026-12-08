package com.golmok.adapter.in.web.dto;

import com.golmok.domain.model.LedgerText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RejectApprovalRequest(
    @NotBlank @Size(max = LedgerText.MEMO_MAX_LENGTH) @Pattern(regexp = "[^\\r\\n]*", message = "사유에 줄바꿈을 넣을 수 없습니다.") String reason) {}
