package com.golmok.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "alley")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlleyJpaEntity {

  @Id private Long id;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
  private Instant createdAt;
}
