package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class FeeStrategiesTest {
    @Test
    void fixedStrategyReturnsTheConfiguredElectricityAndWaterFee() {
        assertThat(new FixedFeeStrategy(new BigDecimal("2.50"))
                .calculate(new BigDecimal("350.00"))).isEqualByComparingTo("2.50");
    }

    @Test
    void percentageStrategyUsesOneAndHalfPercentWithOnePoundMinimum() {
        FeeStrategy strategy = new PercentageFeeStrategy(
                new BigDecimal("1.5"), new BigDecimal("1.00"));
        assertThat(strategy.calculate(new BigDecimal("20.00"))).isEqualByComparingTo("1.00");
        assertThat(strategy.calculate(new BigDecimal("200.00"))).isEqualByComparingTo("3.00");
    }

    @Test
    void tieredStrategyUsesTwoPoundsAtAndBelowTwoHundredAndFourAbove() {
        FeeStrategy strategy = new TieredFeeStrategy(new BigDecimal("200.00"),
                new BigDecimal("2.00"), new BigDecimal("4.00"));
        assertThat(strategy.calculate(new BigDecimal("200.00"))).isEqualByComparingTo("2.00");
        assertThat(strategy.calculate(new BigDecimal("200.01"))).isEqualByComparingTo("4.00");
    }
}
