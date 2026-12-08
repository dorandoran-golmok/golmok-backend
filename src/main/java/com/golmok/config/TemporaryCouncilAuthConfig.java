package com.golmok.config;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@ConditionalOnWebApplication
@EnableConfigurationProperties(CouncilProperties.class)
public class TemporaryCouncilAuthConfig {

  public static final String COUNCIL_ROLE = "COUNCIL";

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return http.csrf(csrf -> csrf.disable())
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.GET, "/api/public/**")
                    .permitAll()
                    .requestMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .requestMatchers("/error")
                    .permitAll()
                    .requestMatchers("/api/admin/**")
                    .hasRole(COUNCIL_ROLE)
                    .anyRequest()
                    .denyAll())
        .httpBasic(Customizer.withDefaults())
        .formLogin(form -> form.disable())
        .logout(logout -> logout.disable())
        .build();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  @Bean
  public UserDetailsService councilUserDetailsService(
      CouncilProperties councilProperties, PasswordEncoder passwordEncoder) {
    List<UserDetails> users =
        councilProperties.users().stream()
            .map(
                user -> {
                  if (user.username() == null
                      || user.username().isBlank()
                      || user.password() == null
                      || user.password().isBlank()) {
                    throw new IllegalStateException("협의체 계정의 아이디와 비밀번호를 환경변수로 설정해야 합니다.");
                  }
                  return User.withUsername(user.username())
                      .password(passwordEncoder.encode(user.password()))
                      .roles(COUNCIL_ROLE)
                      .build();
                })
            .toList();
    if (users.size() < 2) {
      throw new IllegalStateException("지출 승인에는 협의체 계정이 2개 이상 필요합니다.");
    }
    return new InMemoryUserDetailsManager(users);
  }
}
