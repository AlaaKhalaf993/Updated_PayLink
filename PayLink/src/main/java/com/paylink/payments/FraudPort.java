package com.paylink.payments;

import com.paylink.shared.Money;
import java.util.Optional;
import java.util.UUID;

/** What payments needs from the fraud module. */
public interface FraudPort {

  /** Returns why the payment must be refused, or empty if it may continue. */
  Optional<String> rejectionReason(UUID accountId, Money amount);
}
