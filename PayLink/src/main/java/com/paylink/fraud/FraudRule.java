package com.paylink.fraud;

import com.paylink.shared.Money;
import java.util.Optional;
import java.util.UUID;

/** One fraud rule in the chain of responsibility. */
public interface FraudRule {
    Optional<String> check(UUID accountId, Money amount);
}
