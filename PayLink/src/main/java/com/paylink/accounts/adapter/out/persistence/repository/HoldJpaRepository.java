package com.paylink.accounts.adapter.out.persistence.repository;

import com.paylink.accounts.adapter.out.persistence.entity.HoldEntity;
import com.paylink.accounts.domain.enums.HoldStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HoldJpaRepository extends JpaRepository<HoldEntity, UUID> {
    List<HoldEntity> findByWalletId(UUID walletId);
    List<HoldEntity> findByPaymentId(UUID paymentId);
    List<HoldEntity> findByWalletIdOrderByCreatedAtDesc(UUID walletId);
    List<HoldEntity> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT hold FROM HoldEntity hold WHERE hold.paymentId = :paymentId "
            + "AND hold.status = :status")
    Optional<HoldEntity> findByPaymentIdAndStatusForUpdate(
            @Param("paymentId") UUID paymentId, @Param("status") HoldStatus status);
}
