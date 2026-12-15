package com.checkout.payment.gateway.repository;

import com.checkout.payment.gateway.domain.Payment;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/**
 * In-memory store standing in for a database, as the assessment allows. A ConcurrentHashMap is
 * used because requests are handled on many threads at once. Data is lost on restart.
 */
@Repository
public class InMemoryPaymentsRepository implements PaymentsRepository {

  private final Map<UUID, Payment> payments = new ConcurrentHashMap<>();

  @Override
  public void add(Payment payment) {
    Objects.requireNonNull(payment, "payment");
    payments.put(payment.id(), payment);
  }

  @Override
  public Optional<Payment> get(UUID id) {
    return Optional.ofNullable(payments.get(id));
  }
}
