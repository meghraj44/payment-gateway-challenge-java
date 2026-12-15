package com.checkout.payment.gateway.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentTest {

  @Test
  void requiresAnId() {
    assertThatThrownBy(() ->
        new Payment(null, PaymentStatus.AUTHORIZED, "8877", 4, 2030, "GBP", 100))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("id");
  }

  @Test
  void requiresExactlyFourCardDigits() {
    assertThatThrownBy(() ->
        new Payment(UUID.randomUUID(), PaymentStatus.AUTHORIZED, "2222405343248877", 4, 2030,
            "GBP", 100))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
