package com.golmok.application.port.in;

import com.golmok.domain.model.member.CouncilMember;
import com.golmok.domain.model.member.MemberRole;

public interface GetCurrentMemberUseCase {

  CurrentMember me();

  String requireCouncilCode();

  record CurrentMember(long memberId, MemberRole role, CouncilMember council) {}
}
