package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.domain.PaymentStatus;
import java.util.List;

/**
 * Returned when the gateway rejects a request without calling the bank. Every invalid field is
 * listed, so the merchant can fix them all at once.
 */
public record RejectedPaymentResponse(PaymentStatus status, List<ValidationError> errors) {

  public RejectedPaymentResponse(List<ValidationError> errors) {
    this(PaymentStatus.REJECTED, List.copyOf(errors));
  }

  /**
   * One problem with the request.
   *
   * @param field the JSON field name, e.g. "card_number"; absent if the body could not be parsed
   */
  public record ValidationError(String field, String message) {
  }
}
