package com.paylink.billers;

/**
 * Thrown by an inquiry when the biller does not answer or answers something
 * unusable (US-08.3). No money has moved, so the customer is told to try again.
 */
public class BillerUnavailableException extends RuntimeException {

    public BillerUnavailableException(String message) {
        super(message);
    }

    public BillerUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
