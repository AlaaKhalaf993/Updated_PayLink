package com.paylink.accounts.adapter.out.persistence.mapper;

import com.paylink.accounts.adapter.out.persistence.entity.TopUpEntity;
import com.paylink.accounts.domain.TopUp;

public final class TopUpMapper {
    private TopUpMapper() { }

    public static TopUp toDomain(TopUpEntity entity) {
        return new TopUp(entity.getId(), entity.getWalletId(), entity.getFundingSource(),
                entity.getAmount(), entity.getStatus(), entity.getLedgerEntryId(),
                entity.getCreatedAt());
    }
}
