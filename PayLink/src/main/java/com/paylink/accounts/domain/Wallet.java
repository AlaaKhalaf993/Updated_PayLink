package com.paylink.accounts.domain;

import com.paylink.accounts.domain.enums.WalletType;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** Wallet identity and metadata. A balance is deliberately not stored here. */
public record Wallet(UUID id, UUID accountId, WalletType walletType, String currency,
                     LocalDateTime createdAt) {
    public Wallet {
        Objects.requireNonNull(walletType, "walletType");
        currency = currency == null ? "EGP" : currency;
        if (!"EGP".equals(currency)) {
            throw new IllegalArgumentException("PayLink wallets use EGP only");
        }
    }

    public Wallet(UUID accountId, WalletType walletType) {
        this(null, accountId, walletType, "EGP", null);
    }
}
