package com.paylink.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void sameAmountWithDifferentScaleIsEqual() {
        assertThat(Money.of("5")).isEqualTo(Money.of("5.00"));
    }

    @Test
    void addReturnsExactSum() {
        Money result = Money.of("5.00").add(Money.of("2.50"));

        assertThat(result).isEqualTo(Money.of("7.50"));
    }

    @Test
    void toPiastersConvertsEgpToPiasters() {
        assertThat(Money.of("12.50").toPiasters()).isEqualTo(1250L);
    }
}
