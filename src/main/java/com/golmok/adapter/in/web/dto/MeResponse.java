package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.in.GetCurrentMemberUseCase.CurrentMember;
import com.golmok.domain.model.member.MemberRole;

public record MeResponse(long memberId, MemberRole role, CouncilActorResponse council) {

  public static MeResponse from(CurrentMember member) {
    CouncilActorResponse council =
        member.council() == null
            ? null
            : new CouncilActorResponse(member.council().publicCode(), member.council().displayName());
    return new MeResponse(member.memberId(), member.role(), council);
  }
}
