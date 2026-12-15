package com.checkout.payment.gateway.client;

import com.checkout.payment.gateway.configuration.BankProperties;
import com.checkout.payment.gateway.exception.AcquiringBankException;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Sends payments to the acquiring bank. This is the only class that knows the bank's API, and it
 * turns every failure into an {@link AcquiringBankException}.
 */
@Component
public class AcquiringBankClient {

  private static final Logger LOG = LoggerFactory.getLogger(AcquiringBankClient.class);
  private static final String PAYMENTS_PATH = "/payments";

  private final RestTemplate restTemplate;
  private final URI paymentsUri;

  /**
   * Creates the client for the bank configured in {@code bank.*}.
   */
  public AcquiringBankClient(@Qualifier("bankRestTemplate") RestTemplate restTemplate,
      BankProperties bankProperties) {
    this.restTemplate = restTemplate;
    this.paymentsUri = UriComponentsBuilder.fromUri(bankProperties.baseUrl())
        .path(PAYMENTS_PATH)
        .build()
        .toUri();
  }

  /**
   * Asks the bank to authorize a payment.
   *
   * @return true if the bank authorized the payment, false if it declined it
   * @throws AcquiringBankException if the bank could not be reached or did not give an answer
   */
  public boolean authorize(PostPaymentRequest request) {
    BankPaymentRequest bankRequest = BankPaymentRequest.from(request);

    BankPaymentResponse response;
    try {
      response = restTemplate.postForObject(paymentsUri, bankRequest, BankPaymentResponse.class);
    } catch (RestClientException e) {
      // Covers 4xx/5xx responses (e.g. the simulator's 503), timeouts and refused connections.
      LOG.warn("Call to acquiring bank failed for {}: {}", bankRequest, e.getMessage());
      throw new AcquiringBankException("Acquiring bank call failed", e);
    }

    if (response == null) {
      throw new AcquiringBankException("Acquiring bank returned an empty response");
    }
    return response.authorized();
  }
}
