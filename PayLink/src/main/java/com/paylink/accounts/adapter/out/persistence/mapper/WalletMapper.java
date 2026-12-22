package com.paylink.accounts.adapter.out.persistence.mapper;

import com.paylink.accounts.adapter.out.persistence.entity.WalletEntity;
import com.paylink.accounts.domain.Wallet;

public final class WalletMapper {
    private WalletMapper() { }

    public static Wallet toDomain(WalletEntity entity) {
        return new Wallet(entity.getId(), entity.getAccountId(), entity.getWalletType(),
                entity.getCurrency(), entity.getCreatedAt());
    }
}
