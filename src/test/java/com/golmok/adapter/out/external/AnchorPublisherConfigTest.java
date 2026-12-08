package com.golmok.adapter.out.external;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.out.AnchorPublisherPort;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.json.JsonMapper;

class AnchorPublisherConfigTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withBean(JsonMapper.class, () -> JsonMapper.builder().build())
          .withUserConfiguration(AnchorPublisherConfig.class);

  @Test
  void withoutTokenPublishingIsDisabled() {
    runner.run(
        context -> {
          assertThat(context).hasNotFailed();
          assertThat(context.getBean(AnchorPublisherPort.class).enabled()).isFalse();
        });
  }

  @Test
  void withTokenGithubPublisherIsUsed() {
    runner
        .withPropertyValues("golmok.anchor.github.token=test-token")
        .run(
            context -> {
              AnchorPublisherPort port = context.getBean(AnchorPublisherPort.class);
              assertThat(port).isInstanceOf(GithubAnchorPublisher.class);
              assertThat(port.enabled()).isTrue();
            });
  }
}
