package com.checkout.payment.gateway.validation;

import com.checkout.payment.gateway.model.PostPaymentRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Clock;
import java.time.YearMonth;

/**
 * Spring creates this validator and injects the application's Clock, so tests can pin "now".
 */
public class ExpiryDateValidator
    implements ConstraintValidator<ValidExpiryDate, PostPaymentRequest> {

  private final Clock clock;

  public ExpiryDateValidator(Clock clock) {
    this.clock = clock;
  }

  @Override
  public boolean isValid(PostPaymentRequest request, ConstraintValidatorContext context) {
    Integer month = request.expiryMonth();
    Integer year = request.expiryYear();
    if (month == null || year == null || month < 1 || month > 12) {
      return true; // already reported by the field constraints; avoid a duplicate error
    }

    // A card stays valid until the end of its expiry month, so the current month is accepted.
    if (!YearMonth.of(year, month).isBefore(YearMonth.now(clock))) {
      return true;
    }

    // Attach the error to expiry_year so the merchant sees which input to fix.
    context.disableDefaultConstraintViolation();
    context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
        .addPropertyNode("expiryYear")
        .addConstraintViolation();
    return false;
  }
}
