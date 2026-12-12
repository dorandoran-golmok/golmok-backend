package com.golmok.domain.model.member;

import java.time.Instant;

public record Member(long id, String kakaoId, MemberRole role, Instant createdAt, Instant lastLoginAt) {

  public Member {
    if (role == null || createdAt == null) {
      throw new IllegalArgumentException("회원 역할과 가입 시각은 필수입니다.");
    }
  }
}
