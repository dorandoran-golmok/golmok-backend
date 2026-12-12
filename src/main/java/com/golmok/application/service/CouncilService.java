package com.golmok.application.service;

import com.golmok.application.port.in.GetCouncilNamesUseCase;
import com.golmok.application.port.in.ManageCouncilUseCase;
import com.golmok.application.port.out.CouncilMemberRepositoryPort;
import com.golmok.application.port.out.MemberRepositoryPort;
import com.golmok.domain.exception.CouncilCodeTakenException;
import com.golmok.domain.exception.ResourceNotFoundException;
import com.golmok.domain.model.member.CouncilMember;
import com.golmok.domain.model.member.Member;
import com.golmok.domain.model.member.MemberRole;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CouncilService implements ManageCouncilUseCase, GetCouncilNamesUseCase {

  private final MemberRepositoryPort memberRepository;
  private final CouncilMemberRepositoryPort councilRepository;

  @Override
  @Transactional
  public CouncilMember grant(long memberId, String publicCode, String displayName) {
    CouncilMember requested = CouncilMember.appoint(memberId, publicCode, displayName);
    Member member =
        memberRepository
            .findById(memberId)
            .orElseThrow(() -> new ResourceNotFoundException("회원을 찾을 수 없습니다: " + memberId));
    Optional<CouncilMember> byCode = councilRepository.findByCode(requested.publicCode());
    Optional<CouncilMember> byMember = councilRepository.findByMemberId(member.id());
    CouncilMember result;
    if (byCode.isPresent()) {
      CouncilMember existing = byCode.get();
      if (existing.memberId() == null || existing.memberId() != member.id()) {
        throw new CouncilCodeTakenException("이미 쓰였던 공개 코드입니다: " + requested.publicCode());
      }
      if (!existing.displayName().equals(requested.displayName())) {
        throw new CouncilCodeTakenException("공개 코드의 표시 이름은 바꿀 수 없습니다: " + requested.publicCode());
      }
      result = existing.reinstated();
      if (!existing.active()) {
        councilRepository.updateActive(existing.publicCode(), true);
      }
    } else {
      if (byMember.isPresent()) {
        throw new CouncilCodeTakenException(
            "이 회원에게는 이미 공개 코드가 있습니다: " + byMember.get().publicCode());
      }
      councilRepository.insert(requested);
      result = requested;
    }
    memberRepository.updateRole(member.id(), MemberRole.COUNCIL);
    log.info("협의체 위원 지정 memberId={} code={}", member.id(), result.publicCode());
    return result;
  }

  @Override
  @Transactional
  public CouncilMember revoke(String publicCode) {
    CouncilMember existing =
        councilRepository
            .findByCode(publicCode)
            .orElseThrow(() -> new ResourceNotFoundException("공개 코드를 찾을 수 없습니다: " + publicCode));
    if (existing.active()) {
      councilRepository.updateActive(existing.publicCode(), false);
    }
    if (existing.memberId() != null) {
      memberRepository
          .findById(existing.memberId())
          .filter(member -> member.role() == MemberRole.COUNCIL)
          .ifPresent(member -> memberRepository.updateRole(member.id(), MemberRole.GUEST));
    }
    log.info("협의체 위원 해임 code={}", existing.publicCode());
    return existing.revoked();
  }

  @Override
  @Transactional(readOnly = true)
  public Map<String, String> displayNames(Collection<String> publicCodes) {
    if (publicCodes.isEmpty()) {
      return Map.of();
    }
    return councilRepository.displayNames(publicCodes);
  }
}
