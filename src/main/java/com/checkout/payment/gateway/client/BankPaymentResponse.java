package com.checkout.payment.gateway.client;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The acquiring bank's answer to a payment request.
 */
record BankPaymentResponse(
    @JsonProperty("authorized") boolean authorized,
    @JsonProperty("authorization_code") String authorizationCode) {
}
