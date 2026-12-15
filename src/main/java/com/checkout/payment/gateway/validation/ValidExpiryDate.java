package com.checkout.payment.gateway.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Checks that the expiry month and year, taken together, are not in the past. This needs both
 * fields and the current date, so it is a class-level constraint rather than a field annotation.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ExpiryDateValidator.class)
public @interface ValidExpiryDate {

  /**
   * The error message reported when the card has expired.
   */
  String message() default "card has expired";

  /**
   * Validation groups, required by the Bean Validation specification.
   */
  Class<?>[] groups() default {};

  /**
   * Payload for clients of the constraint, required by the Bean Validation specification.
   */
  Class<? extends Payload>[] payload() default {};
}
