package com.checkout.payment.gateway.configuration;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings for the acquiring bank, bound from the {@code bank.*} properties. They are validated at
 * startup, so a missing or malformed value stops the application instead of failing on the first
 * payment.
 *
 * @param baseUrl the bank's base URL, e.g. {@code http://localhost:8080}
 * @param connectTimeout how long to wait for a connection to the bank
 * @param readTimeout how long to wait for the bank's response
 */
@Validated
@ConfigurationProperties(prefix = "bank")
public record BankProperties(
    @NotNull URI baseUrl,
    @NotNull Duration connectTimeout,
    @NotNull Duration readTimeout) {
}
