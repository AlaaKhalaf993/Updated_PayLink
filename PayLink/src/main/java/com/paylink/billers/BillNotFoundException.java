package com.paylink.billers;

/**
 * Thrown by an inquiry when the biller has no bill for the given account (US-08.2).
 */
public class BillNotFoundException extends RuntimeException {

    public BillNotFoundException(String billerAccountRef) {
        super("No bill found for account " + billerAccountRef);
    }
}
