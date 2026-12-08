package com.golmok.adapter.out.persistence;

import com.golmok.domain.model.ApprovalStatus;
import com.golmok.domain.model.ApprovalType;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ApprovalRequestJpaRepository extends JpaRepository<ApprovalRequestJpaEntity, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from ApprovalRequestJpaEntity r where r.id = :id")
  Optional<ApprovalRequestJpaEntity> findByIdForUpdate(@Param("id") Long id);

  boolean existsByTypeAndStatusAndTargetSeq(ApprovalType type, ApprovalStatus status, Long targetSeq);

  Page<ApprovalRequestJpaEntity> findByStatusOrderByIdAsc(ApprovalStatus status, Pageable pageable);

  Page<ApprovalRequestJpaEntity> findByStatusAndTypeOrderByIdAsc(
      ApprovalStatus status, ApprovalType type, Pageable pageable);
}
