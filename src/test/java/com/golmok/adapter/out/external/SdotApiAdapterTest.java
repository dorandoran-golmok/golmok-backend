package com.golmok.adapter.out.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.golmok.application.port.out.SdotClientException;
import com.golmok.domain.model.noise.NoiseCalendar;
import com.golmok.domain.model.noise.NoiseReading;
import com.golmok.domain.model.noise.NoiseSource;
import com.golmok.domain.model.noise.SensingFormat;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class SdotApiAdapterTest {

  private static final String KEY = "TESTKEY123";
  private static final String BASE = "http://sdot.test:8088/" + KEY + "/json/sDoTEnv/";
  private static final LocalDateTime HOUR = LocalDateTime.parse("2026-12-07T23:00");

  private MockRestServiceServer server;
  private SdotApiAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    SdotProperties properties =
        new SdotProperties(
            "http://sdot.test:8088", KEY, "sDoTEnv", 3, Duration.ofSeconds(1), Duration.ofSeconds(1), false);
    adapter = new SdotApiAdapter(builder.build(), JsonMapper.builder().build(), properties);
  }

  private static String fixture(String name) throws IOException {
    return new ClassPathResource("sdot/" + name).getContentAsString(StandardCharsets.UTF_8);
  }

  @Test
  @DisplayName("시간 접두어로 페이지를 끝까지 돌고 등록된 센서만 남기며 두 시각 형식을 모두 읽는다")
  void pagesAndFilters() throws IOException {
    server
        .expect(requestTo(BASE + "1/3/2026-12-07_23"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess(fixture("api_page1.json"), MediaType.APPLICATION_JSON));
    server
        .expect(requestTo(BASE + "4/6/2026-12-07_23"))
        .andRespond(withSuccess(fixture("api_page2.json"), MediaType.APPLICATION_JSON));

    List<NoiseReading> readings =
        adapter.fetchHour(HOUR, Set.of("OC3CL200012", "V02Q1940667", "NOTINRESPONSE"));

    server.verify();
    Instant hour = NoiseCalendar.hourOf(HOUR);
    assertThat(readings)
        .containsExactly(
            new NoiseReading(
                "OC3CL200012",
                hour,
                new BigDecimal("58"),
                new BigDecimal("67"),
                new BigDecimal("60"),
                1,
                NoiseSource.API,
                Instant.parse("2026-12-07T14:07:08Z"),
                SensingFormat.COLON,
                Instant.parse("2026-12-07T14:07:00Z")),
            new NoiseReading(
                "V02Q1940667",
                hour,
                new BigDecimal("59"),
                new BigDecimal("64"),
                new BigDecimal("61"),
                1,
                NoiseSource.API,
                Instant.parse("2026-12-07T15:19:43Z"),
                SensingFormat.DASH,
                Instant.parse("2026-12-07T14:07:53Z")));
  }

  @Test
  @DisplayName("INFO-200(데이터 없음)은 빈 결과, XML로 오는 오류 코드는 이유를 담은 예외")
  void resultCodes() throws IOException {
    server
        .expect(requestTo(BASE + "1/3/2026-12-07_23"))
        .andRespond(withSuccess(fixture("api_no_data.json"), MediaType.APPLICATION_JSON));
    assertThat(adapter.fetchHour(HOUR, Set.of("OC3CL200012"))).isEmpty();

    server.reset();
    server
        .expect(requestTo(BASE + "1/3/2026-12-07_23"))
        .andRespond(withSuccess(fixture("api_invalid_key.xml"), MediaType.TEXT_XML));
    assertThatThrownBy(() -> adapter.fetchHour(HOUR, Set.of("OC3CL200012")))
        .isInstanceOf(SdotClientException.class)
        .satisfies(e -> assertThat(((SdotClientException) e).reason()).isEqualTo("api_INFO-100"));
  }

  @Test
  @DisplayName("HTTP 오류 메시지와 스택에 인증키가 남지 않는다")
  void errorsDoNotLeakKey() {
    server.expect(requestTo(BASE + "1/3/2026-12-07_23")).andRespond(withServerError());

    assertThatThrownBy(() -> adapter.fetchHour(HOUR, Set.of("OC3CL200012")))
        .isInstanceOf(SdotClientException.class)
        .satisfies(
            e -> {
              assertThat(((SdotClientException) e).reason()).isEqualTo("http_500");
              assertThat(e.getMessage()).doesNotContain(KEY);
              assertThat(e.getCause()).isNull();
              assertThat(e.getStackTrace()).isEmpty();
            });
  }

  @Test
  @DisplayName("키가 없으면 호출하지 않고 실패한다")
  void requiresKey() {
    SdotApiAdapter noKey =
        new SdotApiAdapter(
            RestClient.create(),
            JsonMapper.builder().build(),
            new SdotProperties(null, "", null, null, null, null, false));
    assertThatThrownBy(() -> noKey.fetchHour(HOUR, Set.of("OC3CL200012")))
        .isInstanceOf(SdotClientException.class)
        .satisfies(e -> assertThat(((SdotClientException) e).reason()).isEqualTo("no_api_key"));
  }

  @Test
  @DisplayName("값 변환: 빈 문자열은 결측, '44.'은 44, 두 시각 형식은 같은 정시")
  void values() {
    assertThat(SdotValues.decimal("")).isNull();
    assertThat(SdotValues.decimal(" ")).isNull();
    assertThat(SdotValues.decimal("44.")).isEqualByComparingTo("44");
    assertThat(SdotValues.sensingTime("2026-12-07_23:07:00"))
        .isEqualTo(LocalDateTime.parse("2026-12-07T23:07:00"));
    assertThat(SdotValues.sensingTime("2026-12-07_23-07-53"))
        .isEqualTo(LocalDateTime.parse("2026-12-07T23:07:53"));
    assertThat(SdotValues.collectedAt("2026-11-23 00:07:21"))
        .isEqualTo(Instant.parse("2026-11-22T15:07:21Z"));
    assertThat(SdotValues.collectedAt("2026-12-08 00:19:43.0"))
        .isEqualTo(Instant.parse("2026-12-07T15:19:43Z"));
    assertThatThrownBy(() -> SdotValues.sensingTime("2026-12-07 23:07:00"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
