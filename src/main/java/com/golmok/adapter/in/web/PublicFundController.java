package com.golmok.adapter.in.web;

import com.golmok.adapter.in.web.dto.ChainAnchorResponse;
import com.golmok.adapter.in.web.dto.FundSummaryResponse;
import com.golmok.adapter.in.web.dto.JournalEntryResponse;
import com.golmok.adapter.in.web.dto.PageResponse;
import com.golmok.adapter.in.web.dto.ReceiptVerificationResponse;
import com.golmok.application.port.in.GetFundSummaryUseCase;
import com.golmok.application.port.in.PublishAnchorUseCase;
import com.golmok.application.port.in.RecordAnchorUseCase;
import com.golmok.application.port.in.VerifyReceiptUseCase;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicFundController {

  private final GetFundSummaryUseCase getFundSummaryUseCase;
  private final VerifyReceiptUseCase verifyReceiptUseCase;
  private final RecordAnchorUseCase recordAnchorUseCase;
  private final PublishAnchorUseCase publishAnchorUseCase;

  @Value("${golmok.demo.data:false}")
  private boolean demoData;

  @GetMapping("/alleys/{alleyId}/fund/summary")
  public FundSummaryResponse summary(
      @PathVariable long alleyId,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
    return FundSummaryResponse.from(getFundSummaryUseCase.getSummary(alleyId, from, to), demoData);
  }

  @GetMapping("/alleys/{alleyId}/fund/entries")
  public PageResponse<JournalEntryResponse> entries(
      @PathVariable long alleyId,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return PageResponse.from(
        getFundSummaryUseCase.getEntries(alleyId, from, to, page, size),
        JournalEntryResponse::from);
  }

  @GetMapping("/receipts/{receiptNo}")
  public ReceiptVerificationResponse receipt(@PathVariable String receiptNo) {
    return ReceiptVerificationResponse.from(verifyReceiptUseCase.verify(receiptNo));
  }

  @GetMapping("/anchors")
  public PageResponse<ChainAnchorResponse> anchors(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "30") @Min(1) @Max(365) int size) {
    return PageResponse.from(
        recordAnchorUseCase.getAnchors(page, size),
        anchor ->
            ChainAnchorResponse.from(
                anchor, publishAnchorUseCase.fileUrl(anchor.anchorDate()).orElse(null)));
  }
}
