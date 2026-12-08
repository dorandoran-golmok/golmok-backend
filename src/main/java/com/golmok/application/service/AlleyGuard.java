package com.golmok.application.service;

import com.golmok.application.port.out.AlleyQueryPort;
import com.golmok.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class AlleyGuard {

  private final AlleyQueryPort alleyQueryPort;

  void requireExists(long alleyId) {
    if (!alleyQueryPort.exists(alleyId)) {
      throw new ResourceNotFoundException("골목을 찾을 수 없습니다: " + alleyId);
    }
  }
}
