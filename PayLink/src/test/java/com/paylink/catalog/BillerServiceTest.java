package com.paylink.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class BillerServiceTest {

    private final BillerService electricity = new BillerService(
            "ELECTRICITY",
            "Electricity bill",
            "ELECTROCO",
            List.of("meterNumber"),
            new BigDecimal("5.00"),
            new BigDecimal("10000.00"),
            true);

    @Test
    void acceptsAmountInsideLimits() {
        assertThat(electricity.acceptsAmount(new BigDecimal("250.00"))).isTrue();
    }

    @Test
    void acceptsAmountExactlyAtMinAndMax() {
        assertThat(electricity.acceptsAmount(new BigDecimal("5.00"))).isTrue();
        assertThat(electricity.acceptsAmount(new BigDecimal("10000.00"))).isTrue();
    }

    @Test
    void rejectsAmountBelowMinOrAboveMax() {
        assertThat(electricity.acceptsAmount(new BigDecimal("4.99"))).isFalse();
        assertThat(electricity.acceptsAmount(new BigDecimal("10000.01"))).isFalse();
    }
}
