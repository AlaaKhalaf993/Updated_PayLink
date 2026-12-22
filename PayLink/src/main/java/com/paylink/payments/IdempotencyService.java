package com.paylink.payments;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;

/** Makes sure one request with the same key has the effect of one. */
public class IdempotencyService {

    private final IdempotencyStore store;
    private final Clock clock;
    private final Duration timeToLive;

    /** Creates the service. */
    public IdempotencyService(IdempotencyStore store, Clock clock, Duration timeToLive) {
        this.store = store;
        this.clock = clock;
        this.timeToLive = timeToLive;
    }

    /** Runs the action once per (account, key) and replays its response afterwards. */
    public String execute(UUID accountId, String key, String requestHash, Supplier<String> action) {
        Instant now = clock.instant();
        IdempotencyRecord fresh =
                new IdempotencyRecord(accountId, key, requestHash, null, now.plus(timeToLive));

        if (!store.reserve(fresh, now)) {
            IdempotencyRecord existing = store.find(accountId, key)
                    .orElseThrow(() -> new IdempotencyInProgressException(key));
            return replay(existing, requestHash);
        }
        return runAndStore(accountId, key, action);
    }

    private String runAndStore(UUID accountId, String key, Supplier<String> action) {
        try {
            String response = action.get();
            store.complete(accountId, key, response);
            return response;
        } catch (RuntimeException e) {
            store.release(accountId, key);
            throw e;
        }
    }

    private String replay(IdempotencyRecord record, String requestHash) {
        if (!record.requestHash().equals(requestHash)) {
            throw new IdempotencyConflictException(record.key());
        }
        if (record.response() == null) {
            throw new IdempotencyInProgressException(record.key());
        }
        return record.response();
    }
}