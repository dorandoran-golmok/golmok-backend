package com.golmok.config;

import com.golmok.domain.service.ChainHasher;
import com.golmok.domain.service.ChainVerifier;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DomainConfig {

  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }

  @Bean
  public ChainHasher chainHasher() {
    return new ChainHasher();
  }

  @Bean
  public ChainVerifier chainVerifier(ChainHasher chainHasher) {
    return new ChainVerifier(chainHasher);
  }
}
