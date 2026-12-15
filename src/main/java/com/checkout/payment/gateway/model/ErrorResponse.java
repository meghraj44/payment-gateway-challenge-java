package com.checkout.payment.gateway.model;

/**
 * The body of an error response that is not a Rejected payment, e.g. 404 or 502.
 */
public record ErrorResponse(String message) {
}
