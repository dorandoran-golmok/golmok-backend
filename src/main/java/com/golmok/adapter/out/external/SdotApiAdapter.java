package com.golmok.adapter.out.external;

import com.golmok.application.port.out.SdotClientException;
import com.golmok.application.port.out.SdotClientPort;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
public class SdotApiAdapter implements SdotClientPort {

  static final String NO_DATA = "INFO-200";
  static final String OK = "INFO-000";
  private static final Pattern XML_CODE = Pattern.compile("<CODE>([^<]*)</CODE>");

  private final RestClient restClient;
  private final JsonMapper jsonMapper;
  private final SdotProperties properties;

  public SdotApiAdapter(RestClient restClient, JsonMapper jsonMapper, SdotProperties properties) {
    this.restClient = restClient;
    this.jsonMapper = jsonMapper;
    this.properties = properties;
  }

  @Override
  public List<NoiseReading> fetchHour(LocalDateTime sensingHour, Set<String> serials) {
    if (!properties.hasApiKey()) {
      throw new SdotClientException("no_api_key", "SEOUL_OPENAPI_KEY가 설정되지 않았습니다.");
    }
    String prefix = SdotValues.HOUR_PREFIX.format(sensingHour);
    List<NoiseReading> readings = new ArrayList<>();
    int pageSize = properties.pageSize();
    int start = 1;
    int skipped = 0;
    while (true) {
      int end = start + pageSize - 1;
      Page page = parse(get(start, end, prefix));
      for (JsonNode row : page.rows()) {
        String serial = SdotValues.trim(text(row, "SERIAL"));
        if (serial == null || !serials.contains(serial)) {
          continue;
        }
        try {
          readings.add(
              SdotValues.reading(
                  serial,
                  text(row, "SENSING_TIME"),
                  text(row, "MAX_NOISE"),
                  text(row, "AVG_NOISE"),
                  text(row, "MIN_NOISE"),
                  text(row, "DATE"),
                  text(row, "DATA_NO"),
                  NoiseSource.API));
        } catch (RuntimeException e) {
          skipped++;
        }
      }
      if (end >= page.totalCount() || page.rows().isEmpty()) {
        break;
      }
      start = end + 1;
    }
    if (skipped > 0) {
      log.warn("S-DoT 응답에서 형식이 맞지 않는 행 {}건을 건너뛰었습니다. hour={}", skipped, prefix);
    }
    return readings;
  }

  Page parse(String body) {
    if (body == null || body.isBlank()) {
      throw new SdotClientException("empty_body", "S-DoT 응답이 비어 있습니다.");
    }
    String trimmed = body.strip();
    if (trimmed.startsWith("<")) {
      Matcher matcher = XML_CODE.matcher(trimmed);
      String code = matcher.find() ? matcher.group(1).trim() : "";
      if (NO_DATA.equals(code)) {
        return new Page(0, List.of());
      }
      throw new SdotClientException(
          "api_" + (code.isEmpty() ? "unknown" : code), "S-DoT 응답 코드: " + code);
    }
    JsonNode root;
    try {
      root = jsonMapper.readTree(body);
    } catch (JacksonException e) {
      throw new SdotClientException("invalid_body", "S-DoT 응답을 JSON으로 읽을 수 없습니다.");
    }
    JsonNode service = root.path(properties.service());
    JsonNode result = service.isMissingNode() ? root.path("RESULT") : service.path("RESULT");
    String code = result.path("CODE").asString("");
    if (NO_DATA.equals(code)) {
      return new Page(0, List.of());
    }
    if (!OK.equals(code)) {
      throw new SdotClientException(
          "api_" + (code.isEmpty() ? "unknown" : code), "S-DoT 응답 코드: " + code);
    }
    List<JsonNode> rows = new ArrayList<>();
    service.path("row").forEach(rows::add);
    return new Page(service.path("list_total_count").asInt(0), rows);
  }

  private String get(int start, int end, String prefix) {
    URI uri =
        UriComponentsBuilder.fromUriString(properties.baseUrl())
            .pathSegment(
                properties.apiKey(),
                "json",
                properties.service(),
                Integer.toString(start),
                Integer.toString(end),
                prefix)
            .build()
            .encode()
            .toUri();
    try {
      return restClient.get().uri(uri).retrieve().body(String.class);
    } catch (RestClientResponseException e) {
      throw new SdotClientException(
          "http_" + e.getStatusCode().value(), "S-DoT HTTP 오류 " + e.getStatusCode().value());
    } catch (ResourceAccessException e) {
      throw new SdotClientException("io", "S-DoT 연결 실패");
    } catch (RestClientException e) {
      throw new SdotClientException("client", "S-DoT 호출 실패");
    }
  }

  private static String text(JsonNode row, String field) {
    JsonNode node = row.get(field);
    return node == null || node.isNull() ? null : node.asString();
  }

  record Page(int totalCount, List<JsonNode> rows) {}
}
