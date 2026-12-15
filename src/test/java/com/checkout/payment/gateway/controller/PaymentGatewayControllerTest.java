package com.checkout.payment.gateway.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.domain.Payment;
import com.checkout.payment.gateway.domain.PaymentStatus;
import com.checkout.payment.gateway.exception.AcquiringBankException;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Year;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Tests the full HTTP API (routing, JSON, status codes, error handling), with the bank mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentGatewayControllerTest {

  private static final int NEXT_YEAR = Year.now().getValue() + 1;

  @Autowired
  private MockMvc mvc;
  @Autowired
  private PaymentsRepository paymentsRepository;
  @MockBean
  private AcquiringBankClient bankClient;

  private ResultActions postPayment(String json) throws Exception {
    return mvc.perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private static String paymentJson(String cardNumber) {
    return """
        {
          "card_number": "%s",
          "expiry_month": 4,
          "expiry_year": %d,
          "currency": "GBP",
          "amount": 1050,
          "cvv": "123"
        }""".formatted(cardNumber, NEXT_YEAR);
  }

  @Test
  void authorizedPaymentReturns201WithMaskedCardDetails() throws Exception {
    when(bankClient.authorize(any())).thenReturn(true);

    postPayment(paymentJson("2222405343248877"))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.id").isNotEmpty())
        .andExpect(jsonPath("$.status").value("Authorized"))
        .andExpect(jsonPath("$.card_number_last_four").value("8877"))
        .andExpect(jsonPath("$.expiry_month").value(4))
        .andExpect(jsonPath("$.expiry_year").value(NEXT_YEAR))
        .andExpect(jsonPath("$.currency").value("GBP"))
        .andExpect(jsonPath("$.amount").value(1050))
        .andExpect(jsonPath("$.card_number").doesNotExist())
        .andExpect(jsonPath("$.cvv").doesNotExist());
  }

  @Test
  void declinedPaymentReturns201WithDeclinedStatus() throws Exception {
    when(bankClient.authorize(any())).thenReturn(false);

    postPayment(paymentJson("2222405343248112"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("Declined"));
  }

  @Test
  void processedPaymentCanBeRetrieved() throws Exception {
    when(bankClient.authorize(any())).thenReturn(true);

    String body = postPayment(paymentJson("2222405343248877"))
        .andReturn().getResponse().getContentAsString();
    String id = JsonPath.read(body, "$.id");

    mvc.perform(get("/payments/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id))
        .andExpect(jsonPath("$.status").value("Authorized"))
        .andExpect(jsonPath("$.card_number_last_four").value("8877"));
  }

  @Test
  void invalidPaymentIsRejectedWith400AndTheBankIsNotCalled() throws Exception {
    postPayment("""
        {
          "card_number": "1234",
          "expiry_month": 13,
          "expiry_year": %d,
          "currency": "JPY",
          "amount": 1050,
          "cvv": "12"
        }""".formatted(NEXT_YEAR))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.errors.length()").value(4))
        .andExpect(jsonPath("$.errors[0].field").value("card_number"))
        .andExpect(jsonPath("$.errors[0].message").value("must be 14-19 digits"))
        .andExpect(jsonPath("$.errors[1].field").value("currency"))
        .andExpect(jsonPath("$.errors[2].field").value("cvv"))
        .andExpect(jsonPath("$.errors[3].field").value("expiry_month"));

    verify(bankClient, never()).authorize(any());
  }

  @Test
  void emptyBodyIsRejected() throws Exception {
    postPayment("{}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.errors.length()").value(6));
  }

  @Test
  void expiredCardIsRejected() throws Exception {
    postPayment(paymentJson("2222405343248877").replace(String.valueOf(NEXT_YEAR), "2020"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.errors[0].field").value("expiry_year"))
        .andExpect(jsonPath("$.errors[0].message").value("card has expired"));

    verify(bankClient, never()).authorize(any());
  }

  @Test
  void decimalAmountIsRejected() throws Exception {
    postPayment(paymentJson("2222405343248877").replace("1050", "10.50"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.errors[0].field").value("amount"))
        .andExpect(jsonPath("$.errors[0].message").value("has the wrong type"));

    verify(bankClient, never()).authorize(any());
  }

  @Test
  void malformedJsonIsRejected() throws Exception {
    postPayment("{not json")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.errors[0].field").doesNotExist())
        .andExpect(jsonPath("$.errors[0].message").value("request body is not valid JSON"));
  }

  @Test
  void bankFailureReturns502() throws Exception {
    when(bankClient.authorize(any())).thenThrow(new AcquiringBankException("down"));

    postPayment(paymentJson("2222405343248870"))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.message").isNotEmpty());
  }

  @Test
  void existingPaymentIsReturned() throws Exception {
    Payment payment = new Payment(UUID.randomUUID(), PaymentStatus.DECLINED, "4321", 12,
        NEXT_YEAR, "USD", 10);
    paymentsRepository.add(payment);

    mvc.perform(get("/payments/" + payment.id()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("Declined"))
        .andExpect(jsonPath("$.card_number_last_four").value("4321"))
        .andExpect(jsonPath("$.expiry_month").value(12))
        .andExpect(jsonPath("$.expiry_year").value(NEXT_YEAR))
        .andExpect(jsonPath("$.currency").value("USD"))
        .andExpect(jsonPath("$.amount").value(10));
  }

  @Test
  void unknownPaymentReturns404() throws Exception {
    mvc.perform(get("/payments/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Payment not found"));
  }

  @Test
  void unsupportedMethodReturns405() throws Exception {
    mvc.perform(delete("/payments/" + UUID.randomUUID()))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.message").value("DELETE is not supported on this path"));
  }

  @Test
  void nonJsonBodyReturns415() throws Exception {
    mvc.perform(post("/payments").contentType(MediaType.TEXT_PLAIN).content("hello"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.message").value("Content-Type must be application/json"));
  }

  @Test
  void unexpectedErrorReturns500WithoutInternalDetails() throws Exception {
    when(bankClient.authorize(any())).thenThrow(new IllegalStateException("secret internals"));

    postPayment(paymentJson("2222405343248877"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
  }

  @Test
  void locationHeaderIsAnAbsoluteUri() throws Exception {
    when(bankClient.authorize(any())).thenReturn(true);

    String location = postPayment(paymentJson("2222405343248877"))
        .andReturn().getResponse().getHeader("Location");

    assertThat(location).startsWith("http://localhost/payments/");
  }

  @Test
  void nonUuidIdReturns400() throws Exception {
    mvc.perform(get("/payments/not-a-uuid"))
        .andExpect(status().isBadRequest());
  }
}
