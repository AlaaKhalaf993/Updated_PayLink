package com.paylink.catalog;

import java.math.BigDecimal;
import java.util.List;

public record BillerService (
 String code,
        String name,
        String billerCode,
        List<String> requiredInputFields,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        boolean active) {

    public boolean acceptsAmount(BigDecimal amount) {
        return amount.compareTo(minAmount) >= 0
                && amount.compareTo(maxAmount) <= 0;
    }
}
