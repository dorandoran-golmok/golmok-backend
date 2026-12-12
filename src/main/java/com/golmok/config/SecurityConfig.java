package com.golmok.config;

import com.golmok.adapter.in.web.security.AuthenticationMechanism;
import com.golmok.adapter.in.web.security.ProblemSecurityHandler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@ConditionalOnWebApplication
public class SecurityConfig {

  public static final String COUNCIL_ROLE = "COUNCIL";

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      ObjectProvider<AuthenticationMechanism> mechanisms,
      ProblemSecurityHandler problemSecurityHandler)
      throws Exception {
    http.csrf(csrf -> csrf.disable())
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
                    .requestMatchers(HttpMethod.GET, "/api/me")
                    .authenticated()
                    .anyRequest()
                    .denyAll())
        .exceptionHandling(
            exceptions ->
                exceptions
                    .authenticationEntryPoint(problemSecurityHandler)
                    .accessDeniedHandler(problemSecurityHandler))
        .formLogin(form -> form.disable())
        .logout(logout -> logout.disable());
    for (AuthenticationMechanism mechanism : mechanisms.orderedStream().toList()) {
      mechanism.configure(http);
    }
    return http.build();
  }
}
