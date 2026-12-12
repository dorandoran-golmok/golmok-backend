package com.golmok.adapter.in.cli;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@Profile({"import", "admin-cli"})
@ConditionalOnProperty(name = "golmok.cli.exit", havingValue = "true", matchIfMissing = true)
public class CliApplicationExit {

  private final ApplicationContext context;

  public CliApplicationExit(ApplicationContext context) {
    this.context = context;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void exit() {
    System.exit(SpringApplication.exit(context));
  }
}
