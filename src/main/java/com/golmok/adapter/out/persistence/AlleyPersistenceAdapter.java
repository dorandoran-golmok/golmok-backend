package com.golmok.adapter.out.persistence;

import com.golmok.application.port.out.AlleyQueryPort;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class AlleyPersistenceAdapter implements AlleyQueryPort {

  private final AlleyJpaRepository alleyJpaRepository;

  @Override
  public boolean exists(long alleyId) {
    return alleyJpaRepository.existsById(alleyId);
  }

  @Override
  public List<AlleySummary> findAll() {
    return alleyJpaRepository.findAll(Sort.by("id")).stream()
        .map(alley -> new AlleySummary(alley.getId(), alley.getName()))
        .toList();
  }
}
