package com.checkout.payment.gateway.domain;

/**
 * Helpers for handling card numbers without exposing them.
 */
public final class CardNumbers {

  private static final int VISIBLE_DIGITS = 4;
  private static final String MASK = "****";

  private CardNumbers() {
  }

  /**
   * Returns the last four digits, as a String so that a leading zero such as "0123" is kept.
   *
   * @throws IllegalArgumentException if the card number has fewer than four characters
   */
  public static String lastFour(String cardNumber) {
    if (cardNumber == null || cardNumber.length() < VISIBLE_DIGITS) {
      throw new IllegalArgumentException("card number must have at least 4 digits");
    }
    return cardNumber.substring(cardNumber.length() - VISIBLE_DIGITS);
  }

  /**
   * Returns a version that is safe to log, e.g. "****8877". Never throws.
   */
  public static String mask(String cardNumber) {
    if (cardNumber == null || cardNumber.length() < VISIBLE_DIGITS) {
      return MASK;
    }
    return MASK + lastFour(cardNumber);
  }
}
