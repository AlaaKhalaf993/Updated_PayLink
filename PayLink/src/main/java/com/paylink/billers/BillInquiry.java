package com.paylink.billers;

import com.paylink.shared.BillerId;
import com.paylink.shared.ServiceId;

/**
 * A request to look up a bill at a biller before paying (US-08).
 */
public record BillInquiry(BillerId billerId, ServiceId serviceId, String billerAccountRef) {

    public BillInquiry {
        if (billerId == null || serviceId == null) {
            throw new IllegalArgumentException("billerId and serviceId are required");
        }
        if (billerAccountRef == null || billerAccountRef.isBlank()) {
            throw new IllegalArgumentException("billerAccountRef is required");
        }
    }
}
