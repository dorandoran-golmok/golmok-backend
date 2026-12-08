package com.golmok.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ExpenseApprovalRequestJpaRepository
    extends JpaRepository<ExpenseApprovalRequestJpaEntity, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from ExpenseApprovalRequestJpaEntity r where r.id = :id")
  Optional<ExpenseApprovalRequestJpaEntity> findByIdForUpdate(@Param("id") Long id);
}
