package com.checkout.payment.gateway.acceptance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Year;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Step definitions for the payment scenarios. Cucumber creates a new instance for every
 * scenario, so the fields below hold one scenario's state and never leak into the next.
 */
public class PaymentSteps {

  private static final String SIMULATOR_HOST = "localhost";
  private static final int SIMULATOR_PORT = 8080;
  private static final int CONNECT_TIMEOUT_MILLIS = 500;
  private static final String CVV = "123";

  private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT =
      new ParameterizedTypeReference<>() {
      };

  @Autowired
  private TestRestTemplate rest;

  private ResponseEntity<Map<String, Object>> response;
  private Map<String, Object> processedPayment;
  private String cardNumber;

  /**
   * Skips the scenario, rather than failing it, when the simulator is not running.
   */
  @Given("the bank simulator is running")
  public void theBankSimulatorIsRunning() {
    try (Socket socket = new Socket()) {
      socket.connect(new InetSocketAddress(SIMULATOR_HOST, SIMULATOR_PORT),
          CONNECT_TIMEOUT_MILLIS);
    } catch (IOException e) {
      assumeTrue(false, "Bank simulator is not running; start it with docker compose up -d");
    }
  }

  @When("a merchant pays {long} {word} with card {string} expiring {int} next year")
  public void merchantPaysExpiringNextYear(long amount, String currency, String card,
      int month) {
    pay(amount, currency, card, month, Year.now().getValue() + 1);
  }

  @When("a merchant pays {long} {word} with card {string} expiring {int} in {int}")
  public void merchantPaysExpiringIn(long amount, String currency, String card, int month,
      int year) {
    pay(amount, currency, card, month, year);
  }

  /**
   * Processes a payment as setup for a later step, and remembers the response.
   */
  @Given("a merchant has paid {long} {word} with card {string} expiring {int} next year")
  public void merchantHasPaid(long amount, String currency, String card, int month) {
    pay(amount, currency, card, month, Year.now().getValue() + 1);
    assertThat(response.getStatusCode().value()).isEqualTo(201);
    processedPayment = response.getBody();
  }

  @When("the merchant retrieves that payment")
  public void merchantRetrievesThatPayment() {
    merchantRetrievesPayment(String.valueOf(processedPayment.get("id")));
  }

  @When("the merchant retrieves payment {string}")
  public void merchantRetrievesPayment(String id) {
    response = rest.exchange("/payments/" + id, HttpMethod.GET, null, JSON_OBJECT);
  }

  @Then("the response status is {int}")
  public void theResponseStatusIs(int status) {
    assertThat(response.getStatusCode().value()).isEqualTo(status);
  }

  @And("the payment status is {string}")
  public void thePaymentStatusIs(String status) {
    assertThat(response.getBody()).containsEntry("status", status);
  }

  @And("the response shows only the last four card digits {string}")
  public void theResponseShowsOnlyLastFour(String lastFour) {
    assertThat(response.getBody()).containsEntry("card_number_last_four", lastFour);
  }

  /**
   * The full card number and the CVV must never come back to the merchant.
   */
  @And("the response contains no full card number or CVV")
  public void theResponseContainsNoCardData() {
    String body = String.valueOf(response.getBody());
    assertThat(body).doesNotContain(cardNumber);
    assertThat(response.getBody()).doesNotContainKeys("card_number", "cvv");
  }

  @And("the response has a Location header for the payment")
  public void theResponseHasLocationHeader() {
    assertThat(response.getHeaders().getLocation())
        .hasPath("/payments/" + response.getBody().get("id"));
  }

  @And("the error message says the bank is unavailable")
  public void theErrorMessageSaysBankUnavailable() {
    assertThat(String.valueOf(response.getBody().get("message"))).contains("unavailable");
  }

  /**
   * Each row of the table must match one error in the Rejected response.
   */
  @And("the errors include:")
  public void theErrorsInclude(DataTable expected) {
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> errors = (List<Map<String, Object>>) response.getBody()
        .get("errors");
    for (Map<String, String> row : expected.asMaps()) {
      assertThat(errors).anySatisfy(error -> {
        assertThat(error).containsEntry("field", row.get("field"));
        assertThat(error).containsEntry("message", row.get("message"));
      });
    }
  }

  @And("the retrieved payment matches the processed payment")
  public void theRetrievedPaymentMatches() {
    assertThat(response.getBody()).isEqualTo(processedPayment);
  }

  private void pay(long amount, String currency, String card, int month, int year) {
    cardNumber = card;
    Map<String, Object> body = Map.of(
        "card_number", card,
        "expiry_month", month,
        "expiry_year", year,
        "currency", currency,
        "amount", amount,
        "cvv", CVV);
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    response = rest.exchange("/payments", HttpMethod.POST, new HttpEntity<>(body, headers),
        JSON_OBJECT);
  }
}
