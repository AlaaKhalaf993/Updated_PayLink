package com.paylink.payments;

/** The same key was used again with different request data. */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String key) {
        super("Idempotency key reused with different data: " + key);
    }
}