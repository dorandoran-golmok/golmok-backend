package com.golmok.config;

import com.golmok.adapter.in.web.idempotency.IdempotencyAspect;
import com.golmok.adapter.in.web.security.AuthenticationMechanism;
import com.golmok.adapter.in.web.security.ProblemSecurityHandler;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@ConditionalOnWebApplication
@EnableConfigurationProperties(CorsProperties.class)
public class SecurityConfig {

  public static final String COUNCIL_ROLE = "COUNCIL";

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      ObjectProvider<AuthenticationMechanism> mechanisms,
      ProblemSecurityHandler problemSecurityHandler)
      throws Exception {
    http.csrf(csrf -> csrf.disable())
        .cors(Customizer.withDefaults())
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.GET, "/api/public/**")
                    .permitAll()
                    .requestMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .requestMatchers("/error")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**")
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

  @Bean
  public CorsConfigurationSource corsConfigurationSource(CorsProperties corsProperties) {
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    if (corsProperties.allowedOrigins().isEmpty()) {
      return source;
    }
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(corsProperties.allowedOrigins());
    configuration.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
    configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", IdempotencyAspect.HEADER));
    configuration.setExposedHeaders(List.of(IdempotencyAspect.REPLAYED_HEADER));
    configuration.setAllowCredentials(false);
    configuration.setMaxAge(Duration.ofHours(1));
    source.registerCorsConfiguration("/api/**", configuration);
    return source;
  }
}
