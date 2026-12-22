package com.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Strategy for a two-tier fee with an inclusive lower threshold. */
public class TieredFeeStrategy implements FeeStrategy {
    private final BigDecimal threshold;
    private final BigDecimal feeAtOrBelow;
    private final BigDecimal feeAbove;

    public TieredFeeStrategy(BigDecimal threshold, BigDecimal feeAtOrBelow, BigDecimal feeAbove) {
        this.threshold = FixedFeeStrategy.requireNonNegative(threshold, "threshold");
        this.feeAtOrBelow = FixedFeeStrategy.requireNonNegative(feeAtOrBelow, "feeAtOrBelow");
        this.feeAbove = FixedFeeStrategy.requireNonNegative(feeAbove, "feeAbove");
    }

    @Override
    public BigDecimal calculate(BigDecimal paymentAmount) {
        if (paymentAmount == null || paymentAmount.signum() < 0) {
            throw new IllegalArgumentException("paymentAmount must be non-negative");
        }
        BigDecimal fee = paymentAmount.compareTo(threshold) <= 0 ? feeAtOrBelow : feeAbove;
        return fee.setScale(2, RoundingMode.UNNECESSARY);
    }
}
