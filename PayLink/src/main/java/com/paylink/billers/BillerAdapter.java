package com.paylink.billers;

import com.paylink.shared.Reference;
import java.util.Optional;

/**
 * The port every biller integration implements. One adapter per biller.
 * Each adapter converts the biller's own protocol into PayLink's common model.
 */
public interface BillerAdapter {

    /**
     * Looks up a bill. Throws BillNotFoundException or BillerUnavailableException
     * when the account does not exist or the biller does not answer (US-08).
     */
    BillInfo inquire(BillInquiry inquiry);

    /**
     * Sends a payment. Never throws for a slow or failing biller: a timeout
     * is answered with BillerOutcome.UNKNOWN.
     */
    BillerOutcome pay(BillerPayment payment);

    /**
     * Asks the biller about a payment it never answered (FR-13). Empty when the biller
     * has no way to read a payment back, which leaves the payment for reconciliation.
     */
    default Optional<BillerOutcome> status(Reference reference) {
        return Optional.empty();
    }
}
