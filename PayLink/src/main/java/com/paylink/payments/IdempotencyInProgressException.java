package com.paylink.payments;

/** The first request with this key has not finished yet. */
public class IdempotencyInProgressException extends RuntimeException {

    public IdempotencyInProgressException(String key) {
        super("A request with this idempotency key is still running: " + key);
    }
}