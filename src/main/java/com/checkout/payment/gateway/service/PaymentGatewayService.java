package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.domain.CardNumbers;
import com.checkout.payment.gateway.domain.Payment;
import com.checkout.payment.gateway.domain.PaymentStatus;
import com.checkout.payment.gateway.exception.PaymentNotFoundException;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The payment flow: send a validated payment to the bank, then store and return the outcome.
 */
@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final AcquiringBankClient bankClient;
  private final PaymentsRepository paymentsRepository;

  public PaymentGatewayService(AcquiringBankClient bankClient,
      PaymentsRepository paymentsRepository) {
    this.bankClient = bankClient;
    this.paymentsRepository = paymentsRepository;
  }

  /**
   * Sends a payment to the bank and stores the result. The request has already been validated
   * at the API boundary (see PostPaymentRequest), so it is known to be well formed here.
   *
   * @throws com.checkout.payment.gateway.exception.AcquiringBankException if the bank gave no
   *     answer; nothing is stored
   */
  public Payment processPayment(PostPaymentRequest request) {
    boolean authorized = bankClient.authorize(request);

    Payment payment = new Payment(
        UUID.randomUUID(),
        authorized ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED,
        CardNumbers.lastFour(request.cardNumber()),
        request.expiryMonth(),
        request.expiryYear(),
        request.currency(),
        request.amount());
    paymentsRepository.add(payment);

    LOG.info("Processed payment {} with status {}", payment.id(), payment.status());
    return payment;
  }

  /**
   * Returns a previously processed payment.
   *
   * @throws PaymentNotFoundException if no payment has this id
   */
  public Payment getPaymentById(UUID id) {
    return paymentsRepository.get(id).orElseThrow(() -> new PaymentNotFoundException(id));
  }
}
