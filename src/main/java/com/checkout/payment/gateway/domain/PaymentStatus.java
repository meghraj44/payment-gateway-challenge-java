package com.checkout.payment.gateway.domain;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * The outcome of a payment request, serialized in JSON as its display value, e.g. "Authorized".
 */
public enum PaymentStatus {
  AUTHORIZED("Authorized"),
  DECLINED("Declined"),
  REJECTED("Rejected");

  private final String value;

  PaymentStatus(String value) {
    this.value = value;
  }

  @JsonValue
  public String getValue() {
    return value;
  }
}
