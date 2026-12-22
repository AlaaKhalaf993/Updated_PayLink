package com.paylink.payments.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FraudChainTest {

    private final UUID account = UUID.randomUUID();
    private final Money amount = new Money(new BigDecimal("100.00"));

    @Test
    void emptyChainAllowsThePayment() {
        assertThat(new ChainFraudPort(List.of()).rejectionReason(account, amount)).isEmpty();
    }

    @Test
    void firstRuleThatRefusesStopsTheChain() {
        int[] calls = {0};
        ChainFraudPort chain = new ChainFraudPort(List.of(
                (a, m) -> Optional.of("blocked"),
                (a, m) -> {
                    calls[0]++;
                    return Optional.empty();
                }));

        assertThat(chain.rejectionReason(account, amount)).contains("blocked");
        assertThat(calls[0]).isZero();
    }

    @Test
    void dailyLimitCountsWhatWasAlreadySpent() {
        var limit = new BigDecimal("5000");
        assertThat(ChainFraudPort.DailyLimitRule.exceeds(
                new BigDecimal("4900"), new BigDecimal("100"), limit)).isFalse();
        assertThat(ChainFraudPort.DailyLimitRule.exceeds(
                new BigDecimal("4900"), new BigDecimal("100.01"), limit)).isTrue();
    }
}