package com.paylink.shared;

import java.util.Objects;

/**
 * Snapshot of a wallet's balances, always computed from the ledger (FR-5).
 *
 * @param available money the owner can spend now (SUM of ledger available_delta)
 * @param held money reserved for payments not yet confirmed (SUM of ledger held_delta)
 */
public record Balances(Money available, Money held) {

    /** Validates that both components are present. */
    public Balances {
        Objects.requireNonNull(available, "available must not be null");
        Objects.requireNonNull(held, "held must not be null");
    }
}
