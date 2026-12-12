package com.golmok.application.port.in;

import com.golmok.domain.model.member.CouncilMember;

public interface ManageCouncilUseCase {

  CouncilMember grant(long memberId, String publicCode, String displayName);

  CouncilMember revoke(String publicCode);
}
