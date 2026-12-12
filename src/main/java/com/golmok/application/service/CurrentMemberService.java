package com.golmok.application.service;

import com.golmok.application.port.in.GetCurrentMemberUseCase;
import com.golmok.application.port.out.CouncilMemberRepositoryPort;
import com.golmok.application.port.out.CurrentActorPort;
import com.golmok.application.port.out.MemberRepositoryPort;
import com.golmok.domain.exception.NotCouncilMemberException;
import com.golmok.domain.exception.UnauthenticatedException;
import com.golmok.domain.model.member.CouncilMember;
import com.golmok.domain.model.member.Member;
import com.golmok.domain.model.member.MemberRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CurrentMemberService implements GetCurrentMemberUseCase {

  private final CurrentActorPort currentActor;
  private final MemberRepositoryPort memberRepository;
  private final CouncilMemberRepositoryPort councilRepository;

  @Override
  @Transactional(readOnly = true)
  public CurrentMember me() {
    Member member = currentMember();
    CouncilMember council =
        member.role() == MemberRole.COUNCIL
            ? councilRepository.findByMemberId(member.id()).filter(CouncilMember::active).orElse(null)
            : null;
    return new CurrentMember(member.id(), member.role(), council);
  }

  @Override
  @Transactional(readOnly = true)
  public String requireCouncilCode() {
    CurrentMember me = me();
    if (me.council() == null) {
      throw new NotCouncilMemberException("협의체 위원만 할 수 있는 작업입니다.");
    }
    return me.council().publicCode();
  }

  private Member currentMember() {
    long memberId =
        currentActor
            .currentMemberId()
            .orElseThrow(() -> new UnauthenticatedException("로그인이 필요합니다."));
    return memberRepository
        .findById(memberId)
        .orElseThrow(() -> new UnauthenticatedException("회원 정보를 찾을 수 없습니다."));
  }
}
