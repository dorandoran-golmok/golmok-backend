package com.golmok.adapter.out.external;

import com.golmok.application.port.out.AnchorPublisherPort;
import java.net.ProxySelector;
import java.net.http.HttpClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Configuration
@EnableConfigurationProperties(AnchorGithubProperties.class)
public class AnchorPublisherConfig {

  @Bean
  public AnchorPublisherPort anchorPublisherPort(
      AnchorGithubProperties properties, JsonMapper jsonMapper) {
    if (!properties.hasToken()) {
      log.info("ANCHOR_GITHUB_TOKEN이 없어 앵커 GitHub 발행을 끕니다.");
      return new DisabledAnchorPublisher();
    }
    HttpClient httpClient =
        HttpClient.newBuilder()
            .connectTimeout(properties.connectTimeout())
            .proxy(ProxySelector.getDefault())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(properties.readTimeout());
    return new GithubAnchorPublisher(
        RestClient.builder().requestFactory(requestFactory), jsonMapper, properties);
  }
}
