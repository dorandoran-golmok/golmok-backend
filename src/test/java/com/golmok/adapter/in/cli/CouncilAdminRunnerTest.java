package com.golmok.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.in.ManageCouncilUseCase;
import com.golmok.application.port.out.MemberRepositoryPort;
import com.golmok.domain.model.member.MemberRole;
import com.golmok.support.IntegrationTestSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;

class CouncilAdminRunnerTest extends IntegrationTestSupport {

  @Autowired ManageCouncilUseCase manageCouncil;
  @Autowired MemberRepositoryPort memberRepository;

  private int run(String... args) {
    return new CouncilAdminRunner(manageCouncil).execute(new DefaultApplicationArguments(args));
  }

  private static String uniqueCode() {
    return "cli-" + UUID.randomUUID().toString().substring(0, 8);
  }

  private String role(long memberId) {
    return memberRepository.findById(memberId).orElseThrow().role().name();
  }

  private String active(String code) {
    return ownerJdbc()
        .queryForObject("SELECT active::text FROM council_member WHERE public_code = ?", String.class, code);
  }

  @Test
  @DisplayName("지정하면 회원이 COUNCIL이 되고, 해임하면 GUEST로 돌아가며 코드는 남는다")
  void grantAndRevoke() {
    long memberId = memberRepository.create(MemberRole.GUEST).id();
    String code = uniqueCode();

    assertThat(run("--grant-council", "--member-id=" + memberId, "--code=" + code, "--name=협의체 9")).isZero();
    assertThat(role(memberId)).isEqualTo("COUNCIL");
    assertThat(active(code)).isEqualTo("true");

    assertThat(run("--revoke-council", "--code=" + code)).isZero();
    assertThat(role(memberId)).isEqualTo("GUEST");
    assertThat(active(code)).isEqualTo("false");

    assertThat(run("--grant-council", "--member-id=" + memberId, "--code=" + code, "--name=협의체 9")).isZero();
    assertThat(role(memberId)).isEqualTo("COUNCIL");
    assertThat(active(code)).isEqualTo("true");
  }

  @Test
  @DisplayName("이미 쓰였던 공개 코드는 다른 회원에게 줄 수 없고, 한 회원에게 두 번째 코드를 줄 수 없다")
  void duplicateCodeRejected() {
    long first = memberRepository.create(MemberRole.GUEST).id();
    long second = memberRepository.create(MemberRole.GUEST).id();
    String code = uniqueCode();
    assertThat(run("--grant-council", "--member-id=" + first, "--code=" + code, "--name=첫 위원")).isZero();

    assertThat(run("--grant-council", "--member-id=" + second, "--code=" + code, "--name=둘째 위원")).isEqualTo(1);
    assertThat(role(second)).isEqualTo("GUEST");

    assertThat(run("--revoke-council", "--code=" + code)).isZero();
    assertThat(run("--grant-council", "--member-id=" + second, "--code=" + code, "--name=둘째 위원")).isEqualTo(1);

    assertThat(run("--grant-council", "--member-id=" + first, "--code=" + uniqueCode(), "--name=새 코드")).isEqualTo(1);
    assertThat(role(first)).isEqualTo("GUEST");
  }

  @Test
  @DisplayName("인자가 빠지거나 잘못되면 종료 코드 2, 없는 회원·코드는 1로 끝난다")
  void invalidArguments() {
    assertThat(run()).isEqualTo(2);
    assertThat(run("--grant-council", "--revoke-council", "--code=x")).isEqualTo(2);
    assertThat(run("--grant-council", "--code=council-x", "--name=이름")).isEqualTo(2);
    assertThat(run("--grant-council", "--member-id=abc", "--code=council-x", "--name=이름")).isEqualTo(2);
    assertThat(run("--revoke-council")).isEqualTo(2);
    assertThat(run("--grant-council", "--member-id=999999", "--code=" + uniqueCode(), "--name=이름")).isEqualTo(1);
    assertThat(run("--grant-council", "--member-id=1", "--code=Bad_Code", "--name=이름")).isEqualTo(1);
    assertThat(run("--revoke-council", "--code=" + uniqueCode())).isEqualTo(1);
  }
}
