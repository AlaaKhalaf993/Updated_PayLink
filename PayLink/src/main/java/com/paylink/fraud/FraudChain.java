package com.paylink.fraud;

import com.paylink.payments.FraudPort;
import com.paylink.shared.Money;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Runs ordered fraud rules and stops at the first refusal. */
@Component
public class FraudChain implements FraudPort {
    private final List<FraudRule> rules;

    public FraudChain(List<FraudRule> rules) {
        this.rules = List.copyOf(rules);
    }

    @Override
    public Optional<String> rejectionReason(UUID accountId, Money amount) {
        for (FraudRule rule : rules) {
            Optional<String> reason = rule.check(accountId, amount);
            if (reason.isPresent()) {
                return reason;
            }
        }
        return Optional.empty();
    }
}
