package com.checkout.payment.gateway.configuration;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Beans shared across the application.
 */
@Configuration
@EnableConfigurationProperties(BankProperties.class)
public class ApplicationConfiguration {

  /**
   * The HTTP client for the acquiring bank. Timeouts are always set, so a slow bank cannot hold
   * request threads indefinitely.
   */
  @Bean
  public RestTemplate bankRestTemplate(RestTemplateBuilder builder, BankProperties bank) {
    return builder
        .setConnectTimeout(bank.connectTimeout())
        .setReadTimeout(bank.readTimeout())
        .build();
  }

  /**
   * Injected wherever "now" matters (card expiry), so tests can pin the date.
   */
  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
