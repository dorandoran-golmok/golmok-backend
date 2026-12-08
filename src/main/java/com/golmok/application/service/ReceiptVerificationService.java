package com.golmok.application.service;

import com.golmok.application.port.in.VerifyReceiptUseCase;
import com.golmok.application.port.out.ChainTailPort;
import com.golmok.application.port.out.JournalEntryRepositoryPort;
import com.golmok.domain.exception.ResourceNotFoundException;
import com.golmok.domain.model.JournalEntry;
import com.golmok.domain.model.ReceiptNumber;
import com.golmok.domain.service.ChainHasher;
import com.golmok.domain.service.ChainVerification;
import com.golmok.domain.service.ChainVerifier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReceiptVerificationService implements VerifyReceiptUseCase {

  private final JournalEntryRepositoryPort journalEntryRepositoryPort;
  private final ChainTailPort chainTailPort;
  private final ChainHasher chainHasher;
  private final ChainVerifier chainVerifier;

  @Override
  public ReceiptVerification verify(String receiptNo) {
    ReceiptNumber receipt = ReceiptNumber.parse(receiptNo);
    JournalEntry entry =
        journalEntryRepositoryPort
            .findBySeq(receipt.seq())
            .orElseThrow(() -> new ResourceNotFoundException("영수증에 해당하는 전표가 없습니다: " + receiptNo));
    String canonical = chainHasher.canonical(entry, entry.getSeq());
    String recomputed = chainHasher.hash(entry.getPrevHash(), canonical);
    ChainVerification chain =
        chainVerifier.verify(journalEntryRepositoryPort.findAllUpToSeq(entry.getSeq()), entry.getSeq());
    return new ReceiptVerification(
        receipt.value(),
        entry,
        canonical,
        recomputed,
        receipt.matchesHash(entry.getHash()),
        recomputed.equals(entry.getHash()),
        chain,
        chainTailPort.read());
  }
}
