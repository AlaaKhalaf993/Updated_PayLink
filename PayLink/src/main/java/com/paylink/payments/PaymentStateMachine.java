package com.paylink.payments;

/** Decides the next payment status for a trigger. */
public final class PaymentStateMachine {

    private PaymentStateMachine() {
    }

    /** Returns the next status, or throws if the transition is not allowed. */
    public static PaymentStatus next(PaymentStatus current, PaymentTrigger trigger) {
        return PaymentStates.of(current).next(trigger).status();
    }
}