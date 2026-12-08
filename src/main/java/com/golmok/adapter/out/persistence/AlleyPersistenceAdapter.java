package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.AlleyQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class AlleyPersistenceAdapter implements AlleyQueryPort {

  private final AlleyJpaRepository alleyJpaRepository;

  @Override
  public boolean exists(long alleyId) {
    return alleyJpaRepository.existsById(alleyId);
  }
}
