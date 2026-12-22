package com.paylink.accounts.adapter.out.persistence.repository;

import com.paylink.accounts.adapter.out.persistence.entity.LedgerEntryEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Append-only ledger repository. It intentionally exposes no update or delete methods. */
public interface LedgerEntryJpaRepository extends Repository<LedgerEntryEntity, UUID> {
    LedgerEntryEntity save(LedgerEntryEntity entry);
    Optional<LedgerEntryEntity> findById(UUID id);

    @Query("SELECT COALESCE(SUM(entry.availableDelta), 0) FROM LedgerEntryEntity entry "
            + "WHERE entry.walletId = :walletId")
    BigDecimal sumAvailableDeltaByWalletId(@Param("walletId") UUID walletId);

    @Query("SELECT COALESCE(SUM(entry.heldDelta), 0) FROM LedgerEntryEntity entry "
            + "WHERE entry.walletId = :walletId")
    BigDecimal sumHeldDeltaByWalletId(@Param("walletId") UUID walletId);

    List<LedgerEntryEntity> findByWalletIdOrderByCreatedAtDesc(UUID walletId);
    List<LedgerEntryEntity> findByPaymentId(UUID paymentId);
    List<LedgerEntryEntity> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);
}
