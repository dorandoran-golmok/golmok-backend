package com.golmok.application.port.out;

import java.util.Optional;

public interface CurrentActorPort {

  Optional<Long> currentMemberId();
}
