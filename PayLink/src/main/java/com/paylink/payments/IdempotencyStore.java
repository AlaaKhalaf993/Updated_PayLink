package com.paylink.payments;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Storage port. The database adapter relies on a unique constraint (account, key). */
public interface IdempotencyStore {

    Optional<IdempotencyRecord> find(UUID accountId, String key);

    /**
     * Atomically stores the record if the key is free or its old record has expired.
     * Returns false if a live record already exists.
     */
    boolean reserve(IdempotencyRecord record, Instant now);

    void complete(UUID accountId, String key, String response);

    void release(UUID accountId, String key);
}