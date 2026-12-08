package com.golmok.adapter.out.external;

import com.golmok.application.port.out.SdotClientPort;
import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties(SdotProperties.class)
public class SdotClientConfig {

  @Bean
  public SdotClientPort sdotClientPort(
      SdotProperties properties, Environment environment, Clock clock, JsonMapper jsonMapper) {
    if (properties.fake()) {
      if (environment.acceptsProfiles(Profiles.of("prod"))) {
        throw new IllegalStateException("운영 프로필에서는 golmok.sdot.fake를 켤 수 없습니다.");
      }
      return new FakeSdotClient(clock);
    }
    HttpClient httpClient =
        HttpClient.newBuilder()
            .connectTimeout(properties.connectTimeout())
            .proxy(ProxySelector.getDefault())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(properties.readTimeout());
    return new SdotApiAdapter(
        RestClient.builder().requestFactory(requestFactory).build(), jsonMapper, properties);
  }
}
