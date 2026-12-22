package com.paylink.fraud;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.shared.Money;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class FraudChainTest {
    @Test
    void stopsAfterTheFirstRuleThatRejectsThePayment() {
        AtomicBoolean secondRuleCalled = new AtomicBoolean();
        FraudRule first = (accountId, amount) -> Optional.of("blocked");
        FraudRule second = (accountId, amount) -> {
            secondRuleCalled.set(true);
            return Optional.empty();
        };
        FraudChain chain = new FraudChain(List.of(first, second));

        assertThat(chain.rejectionReason(UUID.randomUUID(), Money.of("10.00")))
                .contains("blocked");
        assertThat(secondRuleCalled).isFalse();
    }

    @Test
    void allowsThePaymentWhenEveryRulePasses() {
        FraudChain chain = new FraudChain(List.of(
                (accountId, amount) -> Optional.empty(),
                (accountId, amount) -> Optional.empty()));

        assertThat(chain.rejectionReason(UUID.randomUUID(), Money.of("10.00"))).isEmpty();
    }
}
