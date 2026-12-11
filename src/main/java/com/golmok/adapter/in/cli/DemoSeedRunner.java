package com.golmok.adapter.in.cli;

import com.golmok.application.port.in.SeedDemoLedgerUseCase;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
public class DemoSeedRunner implements ApplicationRunner {

  private final SeedDemoLedgerUseCase seedDemoLedgerUseCase;

  public DemoSeedRunner(SeedDemoLedgerUseCase seedDemoLedgerUseCase, Environment environment) {
    if (environment.acceptsProfiles(Profiles.of("prod"))) {
      throw new IllegalStateException("운영 프로필에서는 demo 프로필을 켤 수 없습니다.");
    }
    this.seedDemoLedgerUseCase = seedDemoLedgerUseCase;
  }

  @Override
  public void run(ApplicationArguments args) {
    seedDemoLedgerUseCase.seed();
  }
}
