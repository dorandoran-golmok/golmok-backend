package com.golmok.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.exception.InvalidReceiptNumberException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReceiptNumberTest {

  @Test
  @DisplayName("형식에 맞는 영수증 번호를 해석한다")
  void parses() {
    ReceiptNumber receipt = ReceiptNumber.parse("R-42-0a1b2c3d");

    assertThat(receipt.seq()).isEqualTo(42L);
    assertThat(receipt.hashPrefix()).isEqualTo("0a1b2c3d");
    assertThat(receipt.matchesHash("0a1b2c3d" + "f".repeat(56))).isTrue();
    assertThat(receipt.matchesHash("ffffffff" + "f".repeat(56))).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "R-0-0a1b2c3d", "R-1-0A1B2C3D", "R-1-0a1b2c3", "X-1-0a1b2c3d", "R-01-0a1b2c3d"})
  @DisplayName("형식이 틀린 영수증 번호는 거부한다")
  void rejectsInvalidFormat(String value) {
    assertThatThrownBy(() -> ReceiptNumber.parse(value))
        .isInstanceOf(InvalidReceiptNumberException.class);
  }
}
