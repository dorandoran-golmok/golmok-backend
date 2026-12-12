package com.golmok.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CorsPropertiesTest {

  @Test
  @DisplayName("쉼표로 나눈 출처의 공백과 빈 값을 정리한다")
  void normalizes() {
    assertThat(new CorsProperties(List.of(" http://localhost:5173", "", "https://golmok.example ")).allowedOrigins())
        .containsExactly("http://localhost:5173", "https://golmok.example");
    assertThat(new CorsProperties(null).allowedOrigins()).isEmpty();
  }

  @Test
  @DisplayName("와일드카드나 경로가 붙은 값은 거절한다")
  void rejectsWildcard() {
    assertThatThrownBy(() -> new CorsProperties(List.of("*"))).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new CorsProperties(List.of("https://golmok.example/app")))
        .isInstanceOf(IllegalStateException.class);
  }
}
