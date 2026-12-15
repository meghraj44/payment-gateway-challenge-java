package com.checkout.payment.gateway.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.checkout.payment.gateway.model.PaymentResponse;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Year;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Runs the whole flow against the real bank simulator. It is skipped when the simulator is not
 * running; start it with {@code docker compose up}.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class BankSimulatorEndToEndTest {

  @Autowired
  private TestRestTemplate rest;

  @BeforeAll
  static void requireSimulator() {
    try (Socket socket = new Socket()) {
      socket.connect(new InetSocketAddress("localhost", 8080), 500);
    } catch (IOException e) {
      assumeTrue(false, "Bank simulator is not running on localhost:8080");
    }
  }

  private ResponseEntity<PaymentResponse> pay(String cardNumber) {
    Map<String, Object> body = Map.of(
        "card_number", cardNumber,
        "expiry_month", 4,
        "expiry_year", Year.now().getValue() + 1,
        "currency", "GBP",
        "amount", 100,
        "cvv", "123");
    return rest.postForEntity("/payments", body, PaymentResponse.class);
  }

  @Test
  void cardEndingInOddDigitIsAuthorizedAndCanBeRetrieved() {
    ResponseEntity<PaymentResponse> created = pay("2222405343248877");

    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(created.getBody().status().getValue()).isEqualTo("Authorized");
    assertThat(created.getBody().cardNumberLastFour()).isEqualTo("8877");

    ResponseEntity<PaymentResponse> fetched =
        rest.getForEntity("/payments/" + created.getBody().id(), PaymentResponse.class);
    assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(fetched.getBody()).isEqualTo(created.getBody());
  }

  @Test
  void cardEndingInEvenDigitIsDeclined() {
    ResponseEntity<PaymentResponse> created = pay("2222405343248112");

    assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(created.getBody().status().getValue()).isEqualTo("Declined");
  }

  @Test
  void cardEndingInZeroGivesBadGateway() {
    assertThat(pay("2222405343248870").getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
  }
}
