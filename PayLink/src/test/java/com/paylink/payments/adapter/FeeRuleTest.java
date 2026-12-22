package com.paylink.payments.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class FeeRuleTest {

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    @Test
    void fixedRuleIgnoresTheAmount() {
        var rule = new JdbcFeePort.Rule("FIXED", bd("2.50"), null, null, null, null, null);
        assertThat(rule.feeFor(bd("100.00"))).isEqualByComparingTo("2.50");
        assertThat(rule.feeFor(bd("9000.00"))).isEqualByComparingTo("2.50");
    }

    @Test
    void percentageRuleRoundsHalfUpAndKeepsTheMinimum() {
        var rule = new JdbcFeePort.Rule("PERCENTAGE", null, bd("1.50"), bd("2.00"), null, null, null);
        assertThat(rule.feeFor(bd("1000.00"))).isEqualByComparingTo("15.00");
        assertThat(rule.feeFor(bd("10.00"))).isEqualByComparingTo("2.00");
    }

    @Test
    void tieredRuleUsesTheThreshold() {
        var rule = new JdbcFeePort.Rule("TIERED", null, null, null, bd("500.00"), bd("3.00"),
                bd("5.00"));
        assertThat(rule.feeFor(bd("500.00"))).isEqualByComparingTo("3.00");
        assertThat(rule.feeFor(bd("500.01"))).isEqualByComparingTo("5.00");
    }
}