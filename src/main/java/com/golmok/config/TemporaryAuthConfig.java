package com.golmok.config;

import com.golmok.adapter.in.web.security.AuthenticationMechanism;
import com.golmok.adapter.in.web.security.MemberPrincipal;
import com.golmok.adapter.in.web.security.ProblemSecurityHandler;
import com.golmok.application.port.in.ManageCouncilUseCase;
import com.golmok.application.port.out.CouncilMemberRepositoryPort;
import com.golmok.application.port.out.MemberRepositoryPort;
import com.golmok.domain.model.member.CouncilMember;
import com.golmok.domain.model.member.MemberRole;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Profile({"local", "test", "demo"})
@ConditionalOnWebApplication
@EnableConfigurationProperties(TemporaryAuthConfig.TemporaryAuthProperties.class)
public class TemporaryAuthConfig {

  public TemporaryAuthConfig(Environment environment) {
    if (environment.acceptsProfiles(Profiles.of("prod"))) {
      throw new IllegalStateException("운영 프로필에서는 임시 인증(HTTP Basic)을 켤 수 없습니다.");
    }
  }

  @ConfigurationProperties("golmok.auth.temporary")
  public record TemporaryAuthProperties(List<Account> accounts) {

    public TemporaryAuthProperties {
      accounts = accounts == null ? List.of() : List.copyOf(accounts);
    }

    public record Account(String username, String password, String councilCode, String councilName) {

      boolean council() {
        return councilCode != null && !councilCode.isBlank();
      }
    }
  }

  @Bean
  public AuthenticationMechanism temporaryBasicAuthentication(ProblemSecurityHandler problemSecurityHandler) {
    return http -> http.httpBasic(basic -> basic.authenticationEntryPoint(problemSecurityHandler));
  }

  @Bean
  public GlobalOpenApiCustomizer temporaryBasicAuthDocumentation() {
    return openApi -> {
      openApi
          .getComponents()
          .addSecuritySchemes(
              "temporaryBasic",
              new SecurityScheme()
                  .type(SecurityScheme.Type.HTTP)
                  .scheme("basic")
                  .description("임시 HTTP Basic. local·test·demo 프로필에서만 켜진다."));
      openApi.getPaths().forEach((path, item) -> {
        if (path.startsWith("/api/admin") || path.startsWith("/api/me")) {
          item.readOperations()
              .forEach(operation -> operation.setSecurity(List.of(new SecurityRequirement().addList("temporaryBasic"))));
        }
      });
    };
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  @Bean
  public TemporaryAccounts temporaryAccounts(
      TemporaryAuthProperties properties,
      PasswordEncoder passwordEncoder,
      JdbcTemplate jdbcTemplate,
      MemberRepositoryPort memberRepository,
      CouncilMemberRepositoryPort councilRepository,
      ManageCouncilUseCase manageCouncil) {
    return new TemporaryAccounts(
        properties.accounts(), passwordEncoder, jdbcTemplate, memberRepository, councilRepository, manageCouncil);
  }

  @Slf4j
  public static class TemporaryAccounts implements UserDetailsService, SmartInitializingSingleton {

    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private final Map<String, TemporaryAuthProperties.Account> accounts = new LinkedHashMap<>();
    private final Map<String, String> encodedPasswords = new LinkedHashMap<>();
    private final JdbcTemplate jdbcTemplate;
    private final MemberRepositoryPort memberRepository;
    private final CouncilMemberRepositoryPort councilRepository;
    private final ManageCouncilUseCase manageCouncil;

    TemporaryAccounts(
        Collection<TemporaryAuthProperties.Account> configured,
        PasswordEncoder passwordEncoder,
        JdbcTemplate jdbcTemplate,
        MemberRepositoryPort memberRepository,
        CouncilMemberRepositoryPort councilRepository,
        ManageCouncilUseCase manageCouncil) {
      this.jdbcTemplate = jdbcTemplate;
      this.memberRepository = memberRepository;
      this.councilRepository = councilRepository;
      this.manageCouncil = manageCouncil;
      for (TemporaryAuthProperties.Account account : configured) {
        if (account.username() == null || account.username().length() > 40
            || !USERNAME.matcher(account.username()).matches()) {
          throw new IllegalStateException("임시 계정 아이디는 영문 소문자, 숫자, 하이픈으로 40자 이내여야 합니다.");
        }
        if (accounts.containsKey(account.username())) {
          throw new IllegalStateException("임시 계정 아이디가 중복됐습니다: " + account.username());
        }
        if (account.password() == null || account.password().isBlank()) {
          if (account.council()) {
            throw new IllegalStateException(
                "협의체 임시 계정의 비밀번호를 환경변수로 설정해야 합니다: " + account.username());
          }
          log.warn("비밀번호가 없어 임시 계정을 건너뜁니다: {}", account.username());
          continue;
        }
        accounts.put(account.username(), account);
        encodedPasswords.put(account.username(), passwordEncoder.encode(account.password()));
      }
      long councilAccounts = accounts.values().stream().filter(TemporaryAuthProperties.Account::council).count();
      if (councilAccounts < 2) {
        throw new IllegalStateException("지출 승인에는 협의체 임시 계정이 2개 이상 필요합니다.");
      }
    }

    @Override
    public void afterSingletonsInstantiated() {
      accounts.values().forEach(this::link);
    }

    private void link(TemporaryAuthProperties.Account account) {
      long memberId =
          linkedMemberId(account.username())
              .orElseGet(
                  () -> {
                    long created = memberRepository.create(MemberRole.GUEST).id();
                    jdbcTemplate.update(
                        "INSERT INTO temporary_login (username, member_id) VALUES (?, ?)",
                        account.username(),
                        created);
                    return created;
                  });
      if (!account.council()) {
        return;
      }
      Optional<CouncilMember> existing = councilRepository.findByCode(account.councilCode());
      if (existing.isEmpty()) {
        manageCouncil.grant(memberId, account.councilCode(), account.councilName());
        return;
      }
      if (existing.get().memberId() == null || existing.get().memberId() != memberId) {
        log.warn("공개 코드가 다른 회원에게 쓰여 임시 계정을 위원으로 지정하지 않습니다: {}", account.councilCode());
      }
    }

    private Optional<Long> linkedMemberId(String username) {
      return jdbcTemplate
          .queryForList("SELECT member_id FROM temporary_login WHERE username = ?", Long.class, username)
          .stream()
          .findFirst();
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
      String password = encodedPasswords.get(username);
      if (password == null) {
        throw new UsernameNotFoundException("임시 계정을 찾을 수 없습니다.");
      }
      return jdbcTemplate
          .query(
              "SELECT m.id, m.role FROM temporary_login t JOIN member m ON m.id = t.member_id "
                  + "WHERE t.username = ?",
              (rs, rowNum) ->
                  new TemporaryUser(
                      username, password, rs.getLong("id"), MemberRole.valueOf(rs.getString("role"))),
              username)
          .stream()
          .findFirst()
          .orElseThrow(() -> new UsernameNotFoundException("임시 계정이 회원과 연결되지 않았습니다."));
    }
  }

  record TemporaryUser(String username, String password, long memberId, MemberRole role)
      implements UserDetails, MemberPrincipal {

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
      return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
      return password;
    }

    @Override
    public String getUsername() {
      return username;
    }

    @Override
    public String toString() {
      return "TemporaryUser[" + username + "]";
    }
  }
}
