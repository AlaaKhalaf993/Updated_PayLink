package com.paylink.fees;

import java.math.BigDecimal;

/** Strategy contract for one fee calculation rule. */
public interface FeeStrategy {
    BigDecimal calculate(BigDecimal paymentAmount);
}
