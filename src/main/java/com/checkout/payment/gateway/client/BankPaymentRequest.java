package com.checkout.payment.gateway.client;

import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The request body the acquiring bank expects. Its field names are fixed by the bank, so they are
 * set explicitly here rather than taken from the application's naming strategy.
 */
record BankPaymentRequest(
    @JsonProperty("card_number") String cardNumber,
    @JsonProperty("expiry_date") String expiryDate,
    @JsonProperty("currency") String currency,
    @JsonProperty("amount") long amount,
    @JsonProperty("cvv") String cvv) {

  /**
   * Maps a validated merchant request to the bank's format.
   */
  static BankPaymentRequest from(PostPaymentRequest request) {
    return new BankPaymentRequest(
        request.cardNumber(),
        expiryDate(request.expiryMonth(), request.expiryYear()),
        request.currency(),
        request.amount(),
        request.cvv());
  }

  /**
   * Formats the expiry as the bank wants it: "MM/YYYY", with the month zero-padded.
   */
  static String expiryDate(int month, int year) {
    return String.format("%02d/%d", month, year);
  }

  /**
   * Never prints the card number or the CVV, so this object is safe to log.
   */
  @Override
  public String toString() {
    return "BankPaymentRequest{expiryDate='" + expiryDate + "', currency='" + currency
        + "', amount=" + amount + '}';
  }
}
