package com.paylink.payments;

import com.paylink.shared.Reference;
import java.util.Optional;
import java.util.UUID;

/** Storage port for payments. */
public interface PaymentRepository {

  void save(Payment payment);

  Optional<Payment> findById(UUID id);

  Optional<Payment> findByReference(Reference reference);
}
