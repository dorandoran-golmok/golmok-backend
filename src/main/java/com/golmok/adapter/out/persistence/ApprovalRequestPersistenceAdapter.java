package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.ApprovalRequestRepositoryPort;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.exception.InvalidReversalException;
import com.golmok.domain.model.ApprovalRequest;
import com.golmok.domain.model.ApprovalStatus;
import com.golmok.domain.model.ApprovalType;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ApprovalRequestPersistenceAdapter implements ApprovalRequestRepositoryPort {

  private static final String PENDING_REVERSAL_INDEX = "uk_approval_request_pending_reversal";

  private final ApprovalRequestJpaRepository approvalRequestJpaRepository;
  private final ApprovalRequestMapper approvalRequestMapper;

  @Override
  public ApprovalRequest save(ApprovalRequest request) {
    try {
      ApprovalRequestJpaEntity saved =
          approvalRequestJpaRepository.saveAndFlush(approvalRequestMapper.toEntity(request));
      return approvalRequestMapper.toDomain(saved);
    } catch (DataIntegrityViolationException e) {
      if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(PENDING_REVERSAL_INDEX)) {
        throw new InvalidReversalException(
            "이미 승인 대기 중인 역분개 기안이 있습니다: " + request.getTargetSeq());
      }
      throw e;
    }
  }

  @Override
  public Optional<ApprovalRequest> findByIdForUpdate(long id) {
    return approvalRequestJpaRepository.findByIdForUpdate(id).map(approvalRequestMapper::toDomain);
  }

  @Override
  public boolean existsPendingReversal(long targetSeq) {
    return approvalRequestJpaRepository.existsByTypeAndStatusAndTargetSeq(
        ApprovalType.REVERSAL, ApprovalStatus.PENDING, targetSeq);
  }

  @Override
  public PageResult<ApprovalRequest> findPage(
      ApprovalStatus status, ApprovalType type, int page, int size) {
    PageRequest pageable = PageRequest.of(page, size);
    Page<ApprovalRequestJpaEntity> result =
        type == null
            ? approvalRequestJpaRepository.findByStatusOrderByIdAsc(status, pageable)
            : approvalRequestJpaRepository.findByStatusAndTypeOrderByIdAsc(status, type, pageable);
    return new PageResult<>(
        result.getContent().stream().map(approvalRequestMapper::toDomain).toList(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }
}
