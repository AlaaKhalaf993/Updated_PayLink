package com.paylink.payments;

/** Things that can happen to a payment and may move it to another state. */
public enum PaymentTrigger {
    HOLD_PLACED,
    CHECKS_FAILED,
    REQUEST_SENT,
    BILLER_CONFIRMED,
    BILLER_REFUSED,
    TIMEOUT,
    HOLD_RELEASED
}