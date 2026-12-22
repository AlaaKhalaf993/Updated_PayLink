package com.paylink.accounts.domain;

import com.paylink.accounts.domain.enums.FundingSource;
import com.paylink.accounts.domain.enums.TopUpStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** A wallet funding request. A successful top-up is booked through a ledger entry. */
public record TopUp(UUID id, UUID walletId, FundingSource fundingSource, BigDecimal amount,
                    TopUpStatus status, UUID ledgerEntryId, LocalDateTime createdAt) {
    public TopUp {
        Objects.requireNonNull(walletId, "walletId");
        Objects.requireNonNull(fundingSource, "fundingSource");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(status, "status");
        amount = amount.setScale(2);
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Top-up amount must be positive");
        }
    }

    public TopUp(UUID walletId, FundingSource fundingSource, BigDecimal amount) {
        this(null, walletId, fundingSource, amount, TopUpStatus.PENDING, null, null);
    }

    public TopUp completed(UUID entryId) {
        return new TopUp(id, walletId, fundingSource, amount, TopUpStatus.SUCCESS,
                entryId, createdAt);
    }
}
