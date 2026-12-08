package com.golmok.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.golmok.domain.exception.InvalidMoneyException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoneyTest {

  @Test
  @DisplayName("음수 금액은 만들 수 없다")
  void rejectsNegative() {
    assertThatThrownBy(() -> Money.won(-1)).isInstanceOf(InvalidMoneyException.class);
  }

  @Test
  @DisplayName("더하기와 빼기, 비교가 원 단위로 동작한다")
  void arithmetic() {
    Money a = Money.won(10_000);
    Money b = Money.won(3_000);

    assertThat(a.plus(b)).isEqualTo(Money.won(13_000));
    assertThat(a.minus(b)).isEqualTo(Money.won(7_000));
    assertThat(a.isGreaterThanOrEqual(b)).isTrue();
    assertThat(b.compareTo(a)).isNegative();
  }

  @Test
  @DisplayName("빼기 결과가 음수면 거부한다")
  void rejectsNegativeSubtraction() {
    assertThatThrownBy(() -> Money.won(1).minus(Money.won(2)))
        .isInstanceOf(InvalidMoneyException.class);
  }

  @Test
  @DisplayName("long 범위를 넘는 합계는 거부한다")
  void rejectsOverflow() {
    assertThatThrownBy(() -> Money.won(Long.MAX_VALUE).plus(Money.won(1)))
        .isInstanceOf(InvalidMoneyException.class);
  }
}
