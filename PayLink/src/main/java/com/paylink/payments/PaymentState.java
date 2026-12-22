package com.paylink.payments;

/** One state of the payment life cycle (State pattern). */
public interface PaymentState {

    /** The status this state represents. */
    PaymentStatus status();

    /** Returns the next state for a trigger, or throws if it is not allowed. */
    PaymentState next(PaymentTrigger trigger);
}