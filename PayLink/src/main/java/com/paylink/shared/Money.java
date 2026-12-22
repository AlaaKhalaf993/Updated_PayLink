package com.paylink.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Money(BigDecimal amount) {

    public Money {
        if (amount == null) {
            throw new IllegalArgumentException("amount is required");
        }
        amount = amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static Money of(String value) {
        return new Money(new BigDecimal(value));
    }

    public Money add(Money other) {
        return new Money(amount.add(other.amount));
    }

    /**
     * The amount in piasters (1 EGP = 100 piasters), used by ElectroCo v2.
     */
    public long toPiasters() {
        return amount.movePointRight(2).longValueExact();
    }
}
