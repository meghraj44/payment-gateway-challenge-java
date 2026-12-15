package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.domain.CardNumbers;
import com.checkout.payment.gateway.validation.ValidExpiryDate;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * A merchant's request to process a card payment. The validation rules are declared on the fields
 * and applied by Spring through {@code @Valid} before the request reaches the service.
 *
 * <p>Every field is a nullable wrapper or String so that missing values are reported as "is
 * required" instead of silently defaulting to 0. The card number and CVV are Strings so that
 * leading zeros are kept.
 *
 * @param amount the amount in the currency's minor unit, e.g. 1050 for USD 10.50
 */
@ValidExpiryDate
public record PostPaymentRequest(

    @Schema(example = "2222405343248877")
    @NotNull(message = REQUIRED)
    @Pattern(regexp = "\\d{14,19}", message = "must be 14-19 digits")
    String cardNumber,

    @Schema(example = "4")
    @NotNull(message = REQUIRED)
    @Min(value = 1, message = MONTH_RANGE)
    @Max(value = 12, message = MONTH_RANGE)
    Integer expiryMonth,

    @Schema(example = "2030")
    @NotNull(message = REQUIRED)
    Integer expiryYear,

    @Schema(example = "GBP", allowableValues = {"GBP", "USD", "EUR"})
    @NotNull(message = REQUIRED)
    @Pattern(regexp = "GBP|USD|EUR", message = "must be one of GBP, USD, EUR")
    String currency,

    @Schema(example = "1050", description = "Amount in the minor currency unit")
    @NotNull(message = REQUIRED)
    @Positive(message = "must be a positive integer in the minor currency unit")
    Long amount,

    @Schema(example = "123")
    @NotNull(message = REQUIRED)
    @Pattern(regexp = "\\d{3,4}", message = "must be 3-4 digits")
    String cvv) {

  private static final String REQUIRED = "is required";
  private static final String MONTH_RANGE = "must be between 1 and 12";

  /**
   * Never prints the full card number or the CVV, so this object is safe to log.
   */
  @Override
  public String toString() {
    return "PostPaymentRequest{"
        + "cardNumber=" + CardNumbers.mask(cardNumber)
        + ", expiryMonth=" + expiryMonth
        + ", expiryYear=" + expiryYear
        + ", currency='" + currency + '\''
        + ", amount=" + amount
        + ", cvv=***"
        + '}';
  }
}
