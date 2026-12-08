package com.golmok.adapter.out.external;

import static org.assertj.core.api.Assertions.assertThat;

import com.golmok.application.port.out.SdotClientPort;
import com.golmok.domain.model.noise.NoiseSource;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.json.JsonMapper;

class SdotClientConfigTest {

  private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-07T14:25:00Z"), ZoneOffset.UTC);

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(SdotClientConfig.class)
          .withBean(Clock.class, () -> CLOCK)
          .withBean(JsonMapper.class, () -> JsonMapper.builder().build());

  @Test
  @DisplayName("기본은 실제 API 어댑터, fake=true면 가짜 클라이언트")
  void selectsClient() {
    runner.run(
        context -> assertThat(context.getBean(SdotClientPort.class)).isInstanceOf(SdotApiAdapter.class));
    runner
        .withPropertyValues("golmok.sdot.fake=true")
        .run(
            context -> {
              SdotClientPort client = context.getBean(SdotClientPort.class);
              assertThat(client).isInstanceOf(FakeSdotClient.class);
              assertThat(
                      client.fetchHour(LocalDateTime.parse("2026-12-07T22:00"), Set.of("FAKESENSOR01")))
                  .singleElement()
                  .satisfies(reading -> assertThat(reading.source()).isEqualTo(NoiseSource.FAKE));
              assertThat(client.fetchHour(LocalDateTime.parse("2026-12-08T00:00"), Set.of("FAKESENSOR01")))
                  .isEmpty();
            });
  }

  @Test
  @DisplayName("운영 프로필에서 fake를 켜면 기동에 실패한다")
  void fakeIsRefusedInProd() {
    runner
        .withPropertyValues("golmok.sdot.fake=true", "spring.profiles.active=prod")
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .rootCause()
                    .hasMessageContaining("운영 프로필에서는 golmok.sdot.fake"));
  }
}
