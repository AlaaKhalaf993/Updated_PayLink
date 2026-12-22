package com.paylink.accounts.domain;

import com.paylink.accounts.domain.enums.LedgerEntryType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** Immutable accounting movement. Corrections are appended as reversal entries. */
public record LedgerEntry(UUID id, UUID walletId, UUID paymentId, UUID refundRequestId,
                          LedgerEntryType entryType, BigDecimal availableDelta,
                          BigDecimal heldDelta, UUID reversesEntryId, LocalDateTime createdAt) {
    public LedgerEntry {
        Objects.requireNonNull(walletId, "walletId");
        Objects.requireNonNull(entryType, "entryType");
        Objects.requireNonNull(availableDelta, "availableDelta");
        Objects.requireNonNull(heldDelta, "heldDelta");
        availableDelta = availableDelta.setScale(2);
        heldDelta = heldDelta.setScale(2);
    }

    public LedgerEntry(UUID walletId, UUID paymentId, UUID refundRequestId,
                       LedgerEntryType entryType, BigDecimal availableDelta,
                       BigDecimal heldDelta, UUID reversesEntryId) {
        this(null, walletId, paymentId, refundRequestId, entryType, availableDelta,
                heldDelta, reversesEntryId, null);
    }
}
