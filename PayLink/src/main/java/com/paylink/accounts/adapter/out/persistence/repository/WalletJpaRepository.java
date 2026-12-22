package com.paylink.accounts.adapter.out.persistence.repository;

import com.paylink.accounts.adapter.out.persistence.entity.WalletEntity;
import com.paylink.accounts.domain.enums.WalletType;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WalletJpaRepository extends JpaRepository<WalletEntity, UUID> {
    Optional<WalletEntity> findByAccountId(UUID accountId);
    List<WalletEntity> findByWalletType(WalletType walletType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT wallet FROM WalletEntity wallet WHERE wallet.id = :walletId")
    Optional<WalletEntity> findByIdForUpdate(@Param("walletId") UUID walletId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT wallet FROM WalletEntity wallet WHERE wallet.accountId = :accountId")
    Optional<WalletEntity> findByAccountIdForUpdate(@Param("accountId") UUID accountId);
}
