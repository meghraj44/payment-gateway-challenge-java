package com.checkout.payment.gateway.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A payment that was sent to the acquiring bank. Only what is safe to store is kept: the full card
 * number and the CVV are never stored.
 *
 * @param cardNumberLastFour the last four card digits, as a String so that leading zeros are kept
 * @param amount the amount in the currency's minor unit
 */
public record Payment(
    UUID id,
    PaymentStatus status,
    String cardNumberLastFour,
    int expiryMonth,
    int expiryYear,
    String currency,
    long amount) {

  private static final int LAST_FOUR_LENGTH = 4;

  /**
   * Enforces the invariants, so an invalid Payment cannot be created anywhere in the code.
   */
  public Payment {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(cardNumberLastFour, "cardNumberLastFour");
    Objects.requireNonNull(currency, "currency");
    if (cardNumberLastFour.length() != LAST_FOUR_LENGTH) {
      throw new IllegalArgumentException("cardNumberLastFour must have exactly 4 characters");
    }
  }
}
