package com.golmok.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI golmokOpenApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("골목상생장부 API")
                .version("v1")
                .description("골목 기금 장부, 영수증 검증, 소음 등급 공개 API"))
        .servers(List.of(new Server().url("/")))
        .components(new Components());
  }
}
