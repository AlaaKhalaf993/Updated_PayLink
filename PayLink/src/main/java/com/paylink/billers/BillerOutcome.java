package com.paylink.billers;

/**
 * What a biller answered to a payment request.
 * CONFIRMED and REFUSED are final. PENDING (TopUpNet replied "accepted")
 * and UNKNOWN (no answer within the 10 second timeout) need a callback
 * or a re-query before the payment can be settled.
 */
public enum BillerOutcome {
    CONFIRMED(true),
    REFUSED(true),
    PENDING(false),
    UNKNOWN(false);

    private final boolean finalOutcome;

    BillerOutcome(boolean finalOutcome) {
        this.finalOutcome = finalOutcome;
    }

    public boolean isFinal() {
        return finalOutcome;
    }

    public boolean requiresFollowUp() {
        return !finalOutcome;
    }
}
