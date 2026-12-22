package com.paylink.billers;

import com.paylink.shared.BillerId;

/**
 * Thrown when no adapter is registered for a biller.
 */
public class UnknownBillerException extends RuntimeException {

    public UnknownBillerException(BillerId billerId) {
        super("No adapter registered for biller " + billerId.value());
    }
}