package com.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Strategy for a fixed service fee. */
public class FixedFeeStrategy implements FeeStrategy {
    private final BigDecimal fixedAmount;

    public FixedFeeStrategy(BigDecimal fixedAmount) {
        this.fixedAmount = requireNonNegative(fixedAmount, "fixedAmount");
    }

    @Override
    public BigDecimal calculate(BigDecimal paymentAmount) {
        return fixedAmount.setScale(2, RoundingMode.UNNECESSARY);
    }

    static BigDecimal requireNonNegative(BigDecimal value, String name) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(name + " must be non-negative");
        }
        return value;
    }
}
