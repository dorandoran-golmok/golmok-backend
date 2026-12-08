package com.golmok.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface ChainTailJpaRepository extends JpaRepository<ChainTailJpaEntity, Integer> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from ChainTailJpaEntity t where t.id = 1")
  Optional<ChainTailJpaEntity> findForUpdate();
}
