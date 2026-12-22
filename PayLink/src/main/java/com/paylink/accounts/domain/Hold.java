package com.paylink.accounts.domain;

import com.paylink.accounts.domain.enums.HoldStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** Funds reserved while a payment is awaiting a final biller result. */
public record Hold(UUID id, UUID walletId, UUID paymentId, BigDecimal amount,
                   HoldStatus status, LocalDateTime createdAt, LocalDateTime releasedAt) {
    public Hold {
        Objects.requireNonNull(walletId, "walletId");
        Objects.requireNonNull(paymentId, "paymentId");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(status, "status");
        amount = amount.setScale(2);
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Hold amount must be positive");
        }
    }

    public Hold(UUID walletId, UUID paymentId, BigDecimal amount) {
        this(null, walletId, paymentId, amount, HoldStatus.ACTIVE, null, null);
    }
}
