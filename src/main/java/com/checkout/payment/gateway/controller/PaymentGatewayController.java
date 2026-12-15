package com.checkout.payment.gateway.controller;

import com.checkout.payment.gateway.domain.Payment;
import com.checkout.payment.gateway.model.ErrorResponse;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.model.RejectedPaymentResponse;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * The merchant-facing API. It only handles HTTP: validation runs before it through
 * {@code @Valid}, the business logic is in the service, and errors are mapped by
 * {@link com.checkout.payment.gateway.exception.CommonExceptionHandler}.
 */
@RestController
@RequestMapping(path = "/payments", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Payments", description = "Process card payments and retrieve their details")
public class PaymentGatewayController {

  private final PaymentGatewayService paymentGatewayService;

  public PaymentGatewayController(PaymentGatewayService paymentGatewayService) {
    this.paymentGatewayService = paymentGatewayService;
  }

  /**
   * Processes a payment. Returns 201 for both Authorized and Declined, since the bank processed
   * the payment either way. An invalid request is rejected with 400 before this method runs, so
   * the bank is never called for it.
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  @Operation(summary = "Process a card payment")
  @ApiResponse(responseCode = "201", description = "Authorized or Declined by the bank")
  @ApiResponse(responseCode = "400", description = "Rejected: invalid request, bank not called",
      content = @Content(schema = @Schema(implementation = RejectedPaymentResponse.class)))
  @ApiResponse(responseCode = "502", description = "The acquiring bank is unavailable",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  public ResponseEntity<PaymentResponse> processPayment(
      @Valid @RequestBody PostPaymentRequest request) {
    Payment payment = paymentGatewayService.processPayment(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(payment.id())
        .toUri();
    return ResponseEntity.created(location).body(PaymentResponse.from(payment));
  }

  /**
   * Retrieves a previously processed payment.
   */
  @GetMapping("/{id}")
  @Operation(summary = "Retrieve a payment's details")
  @ApiResponse(responseCode = "200", description = "The payment")
  @ApiResponse(responseCode = "404", description = "No payment with this id",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  public PaymentResponse getPayment(@PathVariable UUID id) {
    return PaymentResponse.from(paymentGatewayService.getPaymentById(id));
  }
}
