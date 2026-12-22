package com.paylink.payments;

/** Thrown when a trigger is not allowed in the current payment state. */
public class IllegalPaymentTransitionException extends RuntimeException {

    public IllegalPaymentTransitionException(PaymentStatus from, PaymentTrigger trigger) {
        super("Illegal payment transition: " + from + " + " + trigger);
    }
}