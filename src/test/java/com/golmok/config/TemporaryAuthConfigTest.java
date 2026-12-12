package com.golmok.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.golmok.adapter.in.web.security.ProblemSecurityHandler;
import com.golmok.application.port.in.ManageCouncilUseCase;
import com.golmok.application.port.out.CouncilMemberRepositoryPort;
import com.golmok.application.port.out.MemberRepositoryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

class TemporaryAuthConfigTest {

  private final WebApplicationContextRunner runner =
      new WebApplicationContextRunner()
          .withUserConfiguration(TemporaryAuthConfig.class)
          .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
          .withBean(ProblemSecurityHandler.class)
          .withBean(JdbcTemplate.class, () -> mock(JdbcTemplate.class))
          .withBean(MemberRepositoryPort.class, () -> mock(MemberRepositoryPort.class))
          .withBean(CouncilMemberRepositoryPort.class, () -> mock(CouncilMemberRepositoryPort.class))
          .withBean(ManageCouncilUseCase.class, () -> mock(ManageCouncilUseCase.class));

  @Test
  @DisplayName("prod 프로필과 함께 임시 인증이 켜지면 기동에 실패한다")
  void refusedInProd() {
    runner
        .withPropertyValues("spring.profiles.active=prod,demo")
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .hasMessageContaining("운영 프로필에서는 임시 인증"));
  }

  @Test
  @DisplayName("prod 프로필만 켜면 임시 인증 설정은 아예 올라오지 않는다")
  void absentInProd() {
    runner
        .withPropertyValues("spring.profiles.active=prod")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertThat(context).doesNotHaveBean(TemporaryAuthConfig.TemporaryAccounts.class);
            });
  }

  @Test
  @DisplayName("협의체 임시 계정 비밀번호가 비어 있으면 기동에 실패한다")
  void councilPasswordRequired() {
    runner
        .withPropertyValues(
            "spring.profiles.active=local",
            "golmok.auth.temporary.accounts[0].username=council-01",
            "golmok.auth.temporary.accounts[0].password=",
            "golmok.auth.temporary.accounts[0].council-code=council-01",
            "golmok.auth.temporary.accounts[0].council-name=협의체 1")
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .hasMessageContaining("비밀번호를 환경변수로 설정"));
  }
}
