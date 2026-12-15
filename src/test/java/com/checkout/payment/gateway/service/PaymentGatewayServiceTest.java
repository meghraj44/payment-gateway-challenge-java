package com.checkout.payment.gateway.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.domain.Payment;
import com.checkout.payment.gateway.domain.PaymentStatus;
import com.checkout.payment.gateway.exception.AcquiringBankException;
import com.checkout.payment.gateway.exception.PaymentNotFoundException;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.repository.InMemoryPaymentsRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentGatewayServiceTest {

  private final AcquiringBankClient bankClient = mock(AcquiringBankClient.class);
  private final InMemoryPaymentsRepository repository = new InMemoryPaymentsRepository();
  private final PaymentGatewayService service =
      new PaymentGatewayService(bankClient, repository);

  private static PostPaymentRequest validRequest() {
    return new PostPaymentRequest("2222405343248877", 4, 2026, "GBP", 1050L, "123");
  }

  @Test
  void authorizedPaymentIsStoredWithOnlyTheLastFourCardDigits() {
    when(bankClient.authorize(any())).thenReturn(true);

    Payment payment = service.processPayment(validRequest());

    assertThat(payment.status()).isEqualTo(PaymentStatus.AUTHORIZED);
    assertThat(payment.cardNumberLastFour()).isEqualTo("8877");
    assertThat(payment.expiryMonth()).isEqualTo(4);
    assertThat(payment.expiryYear()).isEqualTo(2026);
    assertThat(payment.currency()).isEqualTo("GBP");
    assertThat(payment.amount()).isEqualTo(1050L);
    assertThat(repository.get(payment.id())).contains(payment);
  }

  @Test
  void declinedPaymentIsStored() {
    when(bankClient.authorize(any())).thenReturn(false);

    Payment payment = service.processPayment(validRequest());

    assertThat(payment.status()).isEqualTo(PaymentStatus.DECLINED);
    assertThat(repository.get(payment.id())).contains(payment);
  }

  @Test
  void nothingIsStoredWhenTheBankFails() {
    when(bankClient.authorize(any())).thenThrow(new AcquiringBankException("down"));

    assertThatThrownBy(() -> service.processPayment(validRequest()))
        .isInstanceOf(AcquiringBankException.class);
  }

  @Test
  void lastFourDigitsKeepLeadingZero() {
    when(bankClient.authorize(any())).thenReturn(true);
    PostPaymentRequest request =
        new PostPaymentRequest("2222405343240123", 4, 2026, "GBP", 1050L, "123");

    assertThat(service.processPayment(request).cardNumberLastFour()).isEqualTo("0123");
  }

  @Test
  void unknownPaymentIdIsNotFound() {
    assertThatThrownBy(() -> service.getPaymentById(UUID.randomUUID()))
        .isInstanceOf(PaymentNotFoundException.class);
  }
}
