package com.golmok.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "golmok.council")
public record CouncilProperties(List<CouncilUser> users) {

  public CouncilProperties {
    users = users == null ? List.of() : List.copyOf(users);
  }

  public record CouncilUser(String username, String password) {}
}
