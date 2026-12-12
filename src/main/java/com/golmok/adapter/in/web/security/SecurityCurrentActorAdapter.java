package com.golmok.adapter.in.web.security;

import com.golmok.application.port.out.CurrentActorPort;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
class SecurityCurrentActorAdapter implements CurrentActorPort {

  @Override
  public Optional<Long> currentMemberId() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null
        && authentication.isAuthenticated()
        && authentication.getPrincipal() instanceof MemberPrincipal principal) {
      return Optional.of(principal.memberId());
    }
    return Optional.empty();
  }
}
