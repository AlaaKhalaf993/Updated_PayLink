package com.paylink.payments;

import java.time.Instant;
import java.util.UUID;

/** One stored idempotency key. A null response means the request is still running. */
public record IdempotencyRecord(
        UUID accountId, String key, String requestHash, String response, Instant expiresAt) {

    /** Returns a copy that holds the final response. */
    public IdempotencyRecord withResponse(String newResponse) {
        return new IdempotencyRecord(accountId, key, requestHash, newResponse, expiresAt);
    }
}