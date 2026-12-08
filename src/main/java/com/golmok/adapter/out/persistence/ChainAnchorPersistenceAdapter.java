package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.ChainAnchorRepositoryPort;
import com.golmok.application.port.out.PageResult;
import com.golmok.domain.model.ChainAnchor;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class ChainAnchorPersistenceAdapter implements ChainAnchorRepositoryPort {

  private final ChainAnchorJpaRepository chainAnchorJpaRepository;

  @Override
  public boolean saveIfAbsent(ChainAnchor anchor) {
    return chainAnchorJpaRepository.insertIfAbsent(
            anchor.anchorDate(), anchor.lastSeq(), anchor.lastHash(), anchor.anchoredAt())
        == 1;
  }

  @Override
  public Optional<ChainAnchor> findByDate(LocalDate anchorDate) {
    return chainAnchorJpaRepository.findByAnchorDate(anchorDate).map(this::toDomain);
  }

  @Override
  public PageResult<ChainAnchor> findPage(int page, int size) {
    Page<ChainAnchorJpaEntity> result =
        chainAnchorJpaRepository.findAllByOrderByAnchorDateDesc(PageRequest.of(page, size));
    return new PageResult<>(
        result.getContent().stream().map(this::toDomain).toList(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  public List<ChainAnchor> findUnpublished(int limit) {
    return chainAnchorJpaRepository
        .findByPublishedAtIsNullOrderByAnchorDateAsc(PageRequest.of(0, limit))
        .stream()
        .map(this::toDomain)
        .toList();
  }

  @Override
  @Transactional
  public void markPublished(LocalDate anchorDate, Instant publishedAt) {
    chainAnchorJpaRepository.markPublished(anchorDate, publishedAt);
  }

  @Override
  @Transactional
  public void recordPublishFailure(LocalDate anchorDate, String errorCode) {
    chainAnchorJpaRepository.recordPublishFailure(anchorDate, errorCode);
  }

  private ChainAnchor toDomain(ChainAnchorJpaEntity entity) {
    return new ChainAnchor(
        entity.getAnchorDate(),
        entity.getLastSeq(),
        entity.getLastHash(),
        entity.getAnchoredAt(),
        entity.getPublishedAt());
  }
}
