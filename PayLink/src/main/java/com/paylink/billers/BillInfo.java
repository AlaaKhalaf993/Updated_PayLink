package com.paylink.billers;

import com.paylink.shared.Money;

/**
 * What a biller answered to an inquiry. The fee and the total are not here:
 * the fees module calculates them (US-08.1).
 */
public record BillInfo(String billerAccountRef, Money amountDue) {

    public BillInfo {
        if (billerAccountRef == null || billerAccountRef.isBlank()) {
            throw new IllegalArgumentException("billerAccountRef is required");
        }
        if (amountDue == null) {
            throw new IllegalArgumentException("amountDue is required");
        }
    }
}
