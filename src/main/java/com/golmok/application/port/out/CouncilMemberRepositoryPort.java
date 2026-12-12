package com.golmok.application.port.out;

import com.golmok.domain.model.member.CouncilMember;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface CouncilMemberRepositoryPort {

  Optional<CouncilMember> findByCode(String publicCode);

  Optional<CouncilMember> findByMemberId(long memberId);

  void insert(CouncilMember councilMember);

  void updateActive(String publicCode, boolean active);

  Map<String, String> displayNames(Collection<String> publicCodes);
}
