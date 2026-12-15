package com.checkout.payment.gateway.exception;

import java.io.Serial;

/**
 * The acquiring bank could not be reached or did not give an answer, so the payment's outcome is
 * unknown.
 */
public class AcquiringBankException extends RuntimeException {

  @Serial
  private static final long serialVersionUID = 1L;

  public AcquiringBankException(String message) {
    super(message);
  }

  public AcquiringBankException(String message, Throwable cause) {
    super(message, cause);
  }
}
