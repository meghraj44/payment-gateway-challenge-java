package com.checkout.payment.gateway.exception;

import java.io.Serial;
import java.util.UUID;

/**
 * No payment exists with the requested id.
 */
public class PaymentNotFoundException extends RuntimeException {

  @Serial
  private static final long serialVersionUID = 1L;

  public PaymentNotFoundException(UUID id) {
    super("Payment not found: " + id);
  }
}
