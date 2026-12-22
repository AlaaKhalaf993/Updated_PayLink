package com.paylink.billers;

import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;

/**
 * A payment request sent to a biller. The amount is the bill amount without
 * the fee. The reference is also the idempotency key towards the biller.
 */
public record BillerPayment(
        Reference reference,
        BillerId billerId,
        ServiceId serviceId,
        String billerAccountRef,
        Money amount) {

    public BillerPayment {
        if (reference == null || billerId == null || serviceId == null) {
            throw new IllegalArgumentException("reference, billerId and serviceId are required");
        }
        if (billerAccountRef == null || billerAccountRef.isBlank()) {
            throw new IllegalArgumentException("billerAccountRef is required");
        }
        if (amount == null || amount.amount().signum() <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
    }
}