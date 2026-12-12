package com.golmok.domain.model.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.exception.InvalidCouncilMemberException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CouncilMemberTest {

  @Test
  @DisplayName("공개 코드와 표시 이름으로 위원을 지정하고 해임·복귀하면 활동 여부만 바뀐다")
  void appointRevokeReinstate() {
    CouncilMember appointed = CouncilMember.appoint(7L, "council-03", "  협의체 3 ");

    assertThat(appointed.displayName()).isEqualTo("협의체 3");
    assertThat(appointed.active()).isTrue();
    assertThat(appointed.revoked().active()).isFalse();
    assertThat(appointed.revoked().publicCode()).isEqualTo("council-03");
    assertThat(appointed.revoked().reinstated()).isEqualTo(appointed);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "Council-01", "council_01", "council--01", "-council", "council-", "a|b", "council 01"})
  @DisplayName("공개 코드는 영문 소문자·숫자·하이픈 조합만 허용한다")
  void rejectsInvalidCode(String code) {
    assertThatThrownBy(() -> CouncilMember.appoint(1L, code, "이름"))
        .isInstanceOf(InvalidCouncilMemberException.class);
  }

  @Test
  @DisplayName("공개 코드와 표시 이름은 40자를 넘을 수 없고 이름은 비어 있을 수 없다")
  void rejectsLength() {
    assertThatThrownBy(() -> CouncilMember.appoint(1L, "a".repeat(41), "이름"))
        .isInstanceOf(InvalidCouncilMemberException.class);
    assertThatThrownBy(() -> CouncilMember.appoint(1L, "council-01", "가".repeat(41)))
        .isInstanceOf(InvalidCouncilMemberException.class);
    assertThatThrownBy(() -> CouncilMember.appoint(1L, "council-01", " "))
        .isInstanceOf(InvalidCouncilMemberException.class);
    assertThatThrownBy(() -> CouncilMember.appoint(1L, "council-01", "이름\n둘"))
        .isInstanceOf(InvalidCouncilMemberException.class);
  }

  @Test
  @DisplayName("활동 중인 위원은 회원과 연결돼 있어야 한다")
  void activeNeedsMember() {
    assertThatThrownBy(() -> new CouncilMember(null, "council-01", "이름", true))
        .isInstanceOf(InvalidCouncilMemberException.class);
    assertThat(new CouncilMember(null, "council-01", "이름", false).active()).isFalse();
  }
}
