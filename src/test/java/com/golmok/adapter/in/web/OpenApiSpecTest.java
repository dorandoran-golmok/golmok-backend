package com.golmok.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.golmok.support.IntegrationTestSupport;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class OpenApiSpecTest extends IntegrationTestSupport {

  static final Path COMMITTED = Path.of("docs", "openapi.json");
  static final Path GENERATED = Path.of("build", "openapi", "openapi.json");

  @Autowired MockMvc mockMvc;
  @Autowired JsonMapper jsonMapper;

  @Test
  @DisplayName("생성한 OpenAPI 명세가 docs/openapi.json과 같다")
  void specMatchesCommittedFile() throws Exception {
    String spec =
        mockMvc
                .perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8)
                .strip()
            + "\n";
    Files.createDirectories(GENERATED.getParent());
    Files.writeString(GENERATED, spec, StandardCharsets.UTF_8);

    assertThat(Files.exists(COMMITTED))
        .as("docs/openapi.json이 없습니다. build/openapi/openapi.json을 복사하세요.")
        .isTrue();
    assertThat(spec)
        .as("docs/openapi.json이 최신이 아닙니다. build/openapi/openapi.json을 docs/openapi.json으로 복사하세요.")
        .isEqualTo(Files.readString(COMMITTED, StandardCharsets.UTF_8));
  }

  @Test
  @DisplayName("모든 API에 성공 응답 스키마와 문제 응답(code 목록)이 있다")
  void everyOperationHasSchemas() throws Exception {
    JsonNode spec =
        jsonMapper.readTree(
            mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    assertThat(spec.at("/components/schemas/Problem/properties/code").isMissingNode()).isFalse();
    spec.get("paths")
        .properties()
        .forEach(
            path ->
                path.getValue()
                    .properties()
                    .forEach(
                        operation -> {
                          String name = operation.getKey() + " " + path.getKey();
                          JsonNode responses = operation.getValue().get("responses");
                          boolean success =
                              responses.properties().stream()
                                  .anyMatch(
                                      response ->
                                          response.getKey().startsWith("2")
                                              && !response.getValue().at("/content/application~1json/schema").isMissingNode());
                          assertThat(success).as(name + " 성공 응답 스키마").isTrue();
                          responses.properties().stream()
                              .filter(response -> response.getKey().matches("[45]\\d\\d"))
                              .forEach(
                                  response ->
                                      assertThat(
                                              response
                                                  .getValue()
                                                  .at("/content/application~1problem+json/schema/allOf/1/properties/code/enum")
                                                  .isArray())
                                          .as(name + " " + response.getKey() + " code 목록")
                                          .isTrue());
                        }));
    assertThat(spec.at("/paths/~1api~1admin~1fund~1deposits/post/responses/201").isMissingNode()).isFalse();
    assertThat(spec.at("/paths/~1api~1admin~1fund~1deposits/post/responses/401").isMissingNode()).isFalse();
    assertThat(spec.at("/paths/~1api~1admin~1fund~1deposits/post/responses/422").isMissingNode()).isFalse();
    assertThat(spec.at("/paths/~1api~1public~1receipts~1{receiptNo}/get/responses/404").isMissingNode()).isFalse();
  }

  @Test
  @DisplayName("local·test 프로필에서는 Swagger UI가 열린다")
  void swaggerUiOpen() throws Exception {
    mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
  }
}
