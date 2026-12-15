package com.checkout.payment.gateway.repository;

import com.checkout.payment.gateway.domain.Payment;
import java.util.Optional;
import java.util.UUID;

/**
 * Stores processed payments. The service depends on this interface rather than on a storage
 * technology, so a database-backed implementation can replace the in-memory one without changing
 * the service.
 */
public interface PaymentsRepository {

  void add(Payment payment);

  Optional<Payment> get(UUID id);
}
