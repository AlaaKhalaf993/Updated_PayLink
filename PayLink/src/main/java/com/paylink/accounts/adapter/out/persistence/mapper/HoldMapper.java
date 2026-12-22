package com.paylink.accounts.adapter.out.persistence.mapper;

import com.paylink.accounts.adapter.out.persistence.entity.HoldEntity;
import com.paylink.accounts.domain.Hold;

public final class HoldMapper {
    private HoldMapper() { }

    public static Hold toDomain(HoldEntity entity) {
        return new Hold(entity.getId(), entity.getWalletId(), entity.getPaymentId(),
                entity.getAmount(), entity.getStatus(), entity.getCreatedAt(),
                entity.getReleasedAt());
    }
}
