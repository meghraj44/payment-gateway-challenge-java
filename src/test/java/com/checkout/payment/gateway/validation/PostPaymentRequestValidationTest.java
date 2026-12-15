package com.checkout.payment.gateway.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.checkout.payment.gateway.model.PostPaymentRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorFactory;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Runs the constraints declared on PostPaymentRequest through a real Jakarta Validator, without
 * starting Spring.
 */
class PostPaymentRequestValidationTest {

  // "Now" is pinned to 15 June 2025 so the expiry rules are deterministic.
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2025-06-15T10:00:00Z"), ZoneOffset.UTC);

  private static ValidatorFactory factory;
  private static Validator validator;

  @BeforeAll
  static void createValidator() {
    ConstraintValidatorFactory defaults =
        Validation.byDefaultProvider().configure().getDefaultConstraintValidatorFactory();

    // Spring does this injection in the application; here it is done by hand.
    ConstraintValidatorFactory withClock = new ConstraintValidatorFactory() {
      @Override
      @SuppressWarnings("unchecked")
      public <T extends ConstraintValidator<?, ?>> T getInstance(Class<T> key) {
        return key == ExpiryDateValidator.class
            ? (T) new ExpiryDateValidator(CLOCK)
            : defaults.getInstance(key);
      }

      @Override
      public void releaseInstance(ConstraintValidator<?, ?> instance) {
      }
    };

    factory = Validation.byDefaultProvider().configure()
        .constraintValidatorFactory(withClock)
        .buildValidatorFactory();
    validator = factory.getValidator();
  }

  @AfterAll
  static void close() {
    factory.close();
  }

  /**
   * Returns "field: message" for each violation, which keeps the assertions readable.
   */
  private static Set<String> errors(PostPaymentRequest request) {
    return validator.validate(request).stream()
        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
        .collect(Collectors.toSet());
  }

  private static PostPaymentRequest request(String cardNumber, Integer month, Integer year,
      String currency, Long amount, String cvv) {
    return new PostPaymentRequest(cardNumber, month, year, currency, amount, cvv);
  }

  @Test
  void validRequestHasNoErrors() {
    assertThat(errors(request("2222405343248877", 4, 2026, "GBP", 100L, "123"))).isEmpty();
  }

  @Test
  void missingFieldsAreAllReported() {
    assertThat(errors(request(null, null, null, null, null, null))).containsExactlyInAnyOrder(
        "cardNumber: is required",
        "expiryMonth: is required",
        "expiryYear: is required",
        "currency: is required",
        "amount: is required",
        "cvv: is required");
  }

  @ParameterizedTest
  @ValueSource(strings = {"12345678901234", "1234567890123456789", "0000000000000001"})
  void acceptsCardNumbersOf14To19Digits(String cardNumber) {
    assertThat(errors(request(cardNumber, 4, 2026, "GBP", 100L, "123"))).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"1234567890123", "12345678901234567890", "2222 4053 4324 8877",
      "222240534324887a", ""})
  void rejectsCardNumbersThatAreNot14To19Digits(String cardNumber) {
    assertThat(errors(request(cardNumber, 4, 2026, "GBP", 100L, "123")))
        .containsExactly("cardNumber: must be 14-19 digits");
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 13, -1})
  void rejectsMonthOutside1To12(int month) {
    assertThat(errors(request("2222405343248877", month, 2026, "GBP", 100L, "123")))
        .containsExactly("expiryMonth: must be between 1 and 12");
  }

  @Test
  void rejectsExpiryYearInThePast() {
    assertThat(errors(request("2222405343248877", 12, 2024, "GBP", 100L, "123")))
        .containsExactly("expiryYear: card has expired");
  }

  @Test
  void rejectsExpiryMonthEarlierThisYear() {
    assertThat(errors(request("2222405343248877", 5, 2025, "GBP", 100L, "123")))
        .containsExactly("expiryYear: card has expired");
  }

  @Test
  void acceptsCardExpiringThisMonth() {
    assertThat(errors(request("2222405343248877", 6, 2025, "GBP", 100L, "123"))).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"GBP", "USD", "EUR"})
  void acceptsSupportedCurrencies(String currency) {
    assertThat(errors(request("2222405343248877", 4, 2026, currency, 100L, "123"))).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"JPY", "gbp", "GB", "GBPP", ""})
  void rejectsUnsupportedOrMalformedCurrencies(String currency) {
    assertThat(errors(request("2222405343248877", 4, 2026, currency, 100L, "123")))
        .containsExactly("currency: must be one of GBP, USD, EUR");
  }

  @ParameterizedTest
  @ValueSource(longs = {0, -1})
  void rejectsNonPositiveAmounts(long amount) {
    assertThat(errors(request("2222405343248877", 4, 2026, "GBP", amount, "123")))
        .containsExactly("amount: must be a positive integer in the minor currency unit");
  }

  @ParameterizedTest
  @ValueSource(strings = {"123", "0123"})
  void acceptsCvvOf3Or4Digits(String cvv) {
    assertThat(errors(request("2222405343248877", 4, 2026, "GBP", 100L, cvv))).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"12", "12345", "12a", ""})
  void rejectsCvvThatIsNot3Or4Digits(String cvv) {
    assertThat(errors(request("2222405343248877", 4, 2026, "GBP", 100L, cvv)))
        .containsExactly("cvv: must be 3-4 digits");
  }
}
