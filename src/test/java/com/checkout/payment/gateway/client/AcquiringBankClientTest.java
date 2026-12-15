package com.checkout.payment.gateway.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.checkout.payment.gateway.configuration.ApplicationConfiguration;
import com.checkout.payment.gateway.exception.AcquiringBankException;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

/**
 * Checks the HTTP contract with the bank: the request it sends and how each response is handled.
 */
@RestClientTest(AcquiringBankClient.class)
@Import(ApplicationConfiguration.class)
class AcquiringBankClientTest {

  @Autowired
  private AcquiringBankClient client;
  @Autowired
  private MockRestServiceServer server;

  private static final PostPaymentRequest REQUEST =
      new PostPaymentRequest("2222405343248877", 4, 2026, "GBP", 100L, "0123");

  @Test
  void sendsTheBankItsExpectedFormatAndReturnsAuthorized() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().json("""
            {
              "card_number": "2222405343248877",
              "expiry_date": "04/2026",
              "currency": "GBP",
              "amount": 100,
              "cvv": "0123"
            }""", true))
        .andRespond(withSuccess(
            "{\"authorized\": true, \"authorization_code\": \"abc\"}",
            MediaType.APPLICATION_JSON));

    assertThat(client.authorize(REQUEST)).isTrue();
    server.verify();
  }

  @Test
  void returnsFalseWhenTheBankDeclines() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andRespond(withSuccess(
            "{\"authorized\": false, \"authorization_code\": \"\"}",
            MediaType.APPLICATION_JSON));

    assertThat(client.authorize(REQUEST)).isFalse();
  }

  @Test
  void throwsWhenTheBankIsUnavailable() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andRespond(withServiceUnavailable());

    assertThatThrownBy(() -> client.authorize(REQUEST))
        .isInstanceOf(AcquiringBankException.class);
  }

  @Test
  void throwsWhenTheBankRejectsTheRequest() {
    server.expect(requestTo("http://localhost:8080/payments"))
        .andRespond(withBadRequest());

    assertThatThrownBy(() -> client.authorize(REQUEST))
        .isInstanceOf(AcquiringBankException.class);
  }

  @Test
  void throwsWhenTheBankReturnsAnEmptyBody() {
    server.expect(requestTo("http://localhost:8080/payments")).andRespond(withSuccess());

    assertThatThrownBy(() -> client.authorize(REQUEST))
        .isInstanceOf(AcquiringBankException.class)
        .hasMessageContaining("empty response");
  }

  @Test
  void zeroPadsSingleDigitMonths() {
    assertThat(BankPaymentRequest.expiryDate(4, 2026)).isEqualTo("04/2026");
    assertThat(BankPaymentRequest.expiryDate(11, 2026)).isEqualTo("11/2026");
  }
}
