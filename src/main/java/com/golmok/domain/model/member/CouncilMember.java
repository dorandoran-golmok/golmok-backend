package com.golmok.domain.model.member;

import com.golmok.domain.exception.InvalidCouncilMemberException;
import java.util.regex.Pattern;

public record CouncilMember(Long memberId, String publicCode, String displayName, boolean active) {

  public static final int MAX_LENGTH = 40;
  private static final Pattern CODE = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

  public CouncilMember {
    if (publicCode == null || publicCode.length() > MAX_LENGTH || !CODE.matcher(publicCode).matches()) {
      throw new InvalidCouncilMemberException(
          "공개 코드는 영문 소문자, 숫자, 하이픈으로 " + MAX_LENGTH + "자 이내여야 합니다(예: council-01).");
    }
    if (displayName == null || displayName.isBlank() || displayName.length() > MAX_LENGTH
        || displayName.chars().anyMatch(Character::isISOControl)) {
      throw new InvalidCouncilMemberException("표시 이름은 1~" + MAX_LENGTH + "자여야 합니다.");
    }
    displayName = displayName.strip();
    if (active && memberId == null) {
      throw new InvalidCouncilMemberException("활동 중인 협의체 위원은 회원과 연결돼야 합니다.");
    }
  }

  public static CouncilMember appoint(long memberId, String publicCode, String displayName) {
    return new CouncilMember(memberId, publicCode, displayName, true);
  }

  public CouncilMember revoked() {
    return new CouncilMember(memberId, publicCode, displayName, false);
  }

  public CouncilMember reinstated() {
    return new CouncilMember(memberId, publicCode, displayName, true);
  }
}
