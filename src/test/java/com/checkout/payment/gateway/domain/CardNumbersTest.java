package com.checkout.payment.gateway.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CardNumbersTest {

  @Test
  void lastFourReturnsTheFinalFourDigits() {
    assertThat(CardNumbers.lastFour("2222405343248877")).isEqualTo("8877");
  }

  @Test
  void lastFourKeepsLeadingZero() {
    assertThat(CardNumbers.lastFour("2222405343240123")).isEqualTo("0123");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"123"})
  void lastFourRejectsCardNumbersShorterThanFourDigits(String cardNumber) {
    assertThatThrownBy(() -> CardNumbers.lastFour(cardNumber))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void maskShowsOnlyTheLastFourDigits() {
    assertThat(CardNumbers.mask("2222405343248877")).isEqualTo("****8877");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"123"})
  void maskNeverThrows(String cardNumber) {
    assertThat(CardNumbers.mask(cardNumber)).isEqualTo("****");
  }
}
