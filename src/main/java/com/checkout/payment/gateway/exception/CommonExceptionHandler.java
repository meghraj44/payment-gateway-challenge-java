package com.checkout.payment.gateway.exception;

import com.checkout.payment.gateway.model.ErrorResponse;
import com.checkout.payment.gateway.model.RejectedPaymentResponse;
import com.checkout.payment.gateway.model.RejectedPaymentResponse.ValidationError;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Maps exceptions to HTTP responses in one place, so controllers and services only throw
 * meaningful exceptions and never build error responses themselves.
 */
@RestControllerAdvice
public class CommonExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(CommonExceptionHandler.class);

  private static final PropertyNamingStrategies.NamingBase SNAKE_CASE =
      (PropertyNamingStrategies.NamingBase) PropertyNamingStrategies.SNAKE_CASE;

  /**
   * The request failed its validation constraints: Rejected, and the bank is never called.
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public RejectedPaymentResponse handleInvalid(MethodArgumentNotValidException ex) {
    List<ValidationError> errors = ex.getBindingResult().getFieldErrors().stream()
        // Java names (cardNumber) are reported as the JSON names the merchant sent (card_number).
        .map(e -> new ValidationError(SNAKE_CASE.translate(e.getField()), e.getDefaultMessage()))
        .sorted(Comparator.comparing(ValidationError::field)
            .thenComparing(ValidationError::message))
        .toList();
    return new RejectedPaymentResponse(errors);
  }

  /**
   * A body that cannot be parsed (malformed JSON, or a value of the wrong type such as an amount of
   * 10.5) is also invalid information, so it is rejected in the same way.
   */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public RejectedPaymentResponse handleUnreadable(HttpMessageNotReadableException ex) {
    // The exception message can echo the request body, so only its type is logged.
    LOG.info("Rejected unreadable payment request ({})", ex.getClass().getSimpleName());

    if (ex.getCause() instanceof JsonMappingException mapping && !mapping.getPath().isEmpty()) {
      // The path holds the JSON field name as sent, e.g. "amount".
      String field = mapping.getPath().get(mapping.getPath().size() - 1).getFieldName();
      return new RejectedPaymentResponse(List.of(new ValidationError(field, "has the wrong type")));
    }
    return new RejectedPaymentResponse(
        List.of(new ValidationError(null, "request body is not valid JSON")));
  }

  @ExceptionHandler(PaymentNotFoundException.class)
  @ResponseStatus(HttpStatus.NOT_FOUND)
  public ErrorResponse handleNotFound(PaymentNotFoundException ex) {
    LOG.debug(ex.getMessage());
    return new ErrorResponse("Payment not found");
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public ErrorResponse handleBadId(MethodArgumentTypeMismatchException ex) {
    return new ErrorResponse("Payment id must be a valid UUID");
  }

  /**
   * The bank gave no answer, so the payment's outcome is unknown. Nothing is stored, and the
   * merchant gets a 502 telling them the upstream call failed.
   */
  @ExceptionHandler(AcquiringBankException.class)
  @ResponseStatus(HttpStatus.BAD_GATEWAY)
  public ErrorResponse handleBankFailure(AcquiringBankException ex) {
    LOG.error("Acquiring bank failure", ex);
    return new ErrorResponse("The acquiring bank is unavailable, please try again later");
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
  public ErrorResponse handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
    return new ErrorResponse(ex.getMethod() + " is not supported on this path");
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
  public ErrorResponse handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex) {
    return new ErrorResponse("Content-Type must be application/json");
  }

  /**
   * Last resort for anything unexpected. The details are logged but never returned, so internal
   * information such as stack traces does not reach the merchant.
   */
  @ExceptionHandler(Exception.class)
  @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
  public ErrorResponse handleUnexpected(Exception ex) {
    LOG.error("Unexpected error", ex);
    return new ErrorResponse("An unexpected error occurred");
  }
}
