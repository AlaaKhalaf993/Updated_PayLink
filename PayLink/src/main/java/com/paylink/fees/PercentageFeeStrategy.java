package com.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Strategy for a percentage fee with a configurable minimum. */
public class PercentageFeeStrategy implements FeeStrategy {
    private final BigDecimal percentage;
    private final BigDecimal minimumFee;

    public PercentageFeeStrategy(BigDecimal percentage, BigDecimal minimumFee) {
        this.percentage = FixedFeeStrategy.requireNonNegative(percentage, "percentage");
        this.minimumFee = FixedFeeStrategy.requireNonNegative(minimumFee, "minimumFee");
    }

    @Override
    public BigDecimal calculate(BigDecimal paymentAmount) {
        if (paymentAmount == null || paymentAmount.signum() < 0) {
            throw new IllegalArgumentException("paymentAmount must be non-negative");
        }
        BigDecimal percentageFee = paymentAmount.multiply(percentage)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return percentageFee.max(minimumFee).setScale(2, RoundingMode.HALF_UP);
    }
}
