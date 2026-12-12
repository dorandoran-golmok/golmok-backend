package com.golmok.application.port.out;

import com.golmok.domain.model.member.Member;
import com.golmok.domain.model.member.MemberRole;
import java.util.Optional;

public interface MemberRepositoryPort {

  Member create(MemberRole role);

  Optional<Member> findById(long id);

  void updateRole(long id, MemberRole role);
}
