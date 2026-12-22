package com.paylink.accounts.adapter.out.persistence.mapper;

import com.paylink.accounts.adapter.out.persistence.entity.LedgerEntryEntity;
import com.paylink.accounts.domain.LedgerEntry;

public final class LedgerEntryMapper {
    private LedgerEntryMapper() { }

    public static LedgerEntryEntity toEntity(LedgerEntry entry) {
        return new LedgerEntryEntity(entry.walletId(), entry.paymentId(), entry.refundRequestId(),
                entry.entryType(), entry.availableDelta(), entry.heldDelta(),
                entry.reversesEntryId());
    }

    public static LedgerEntry toDomain(LedgerEntryEntity entity) {
        return new LedgerEntry(entity.getId(), entity.getWalletId(), entity.getPaymentId(),
                entity.getRefundRequestId(), entity.getEntryType(), entity.getAvailableDelta(),
                entity.getHeldDelta(), entity.getReversesEntryId(), entity.getCreatedAt());
    }
}
