package com.paylink.shared;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.UUID;

/**
 * Published by payments after the transaction commits, consumed by notifications
 * (and later by reconciliation). It lives in shared so no module imports another module.
 *
 * <p>{@code eventId} exists because the broker delivers at least once (ADR-06), so the
 * notification consumer needs a key to drop a redelivery instead of sending a second SMS.
 */
public record PaymentEvent(
        UUID eventId,
        UUID paymentId,
        UUID accountId,
        Reference reference,
        Money amount,
        String newStatus,
        String failureReason,
        Instant occurredAt) {

    public PaymentEvent {
        if (eventId == null) {
            eventId = UUID.randomUUID();
        }
        require(paymentId != null, "paymentId");
        require(accountId != null, "accountId");
        require(reference != null, "reference");
        require(amount != null, "amount");
        require(newStatus != null && !newStatus.isBlank(), "newStatus");
        if (occurredAt == null) {
            occurredAt = Instant.now();
        }
    }

    /**
     * The same event without a caller-supplied id, for the in-process transport and the existing
     * call sites. The id is generated above.
     */
    public PaymentEvent(
            UUID paymentId,
            UUID accountId,
            Reference reference,
            Money amount,
            String newStatus,
            String failureReason,
            Instant occurredAt) {
        this(null, paymentId, accountId, reference, amount, newStatus, failureReason, occurredAt);
    }

    /** True when the customer must be told why (FR-22, glossary failureReason). */
    @JsonIgnore
    public boolean isFailure() {
        return "FAILED".equals(newStatus) || "REJECTED".equals(newStatus);
    }

    private static void require(boolean condition, String name) {
        if (!condition) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}
