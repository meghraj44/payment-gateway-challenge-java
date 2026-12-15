package com.checkout.payment.gateway.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Card data must never reach the logs, and requests are logged through toString().
 */
class PostPaymentRequestTest {

  @Test
  void toStringMasksTheCardNumberAndCvv() {
    PostPaymentRequest request =
        new PostPaymentRequest("2222405343248877", 4, 2030, "GBP", 100L, "9876");

    assertThat(request.toString())
        .doesNotContain("2222405343248877")
        .doesNotContain("9876")
        .contains("****8877")
        .contains("cvv=***");
  }
}
