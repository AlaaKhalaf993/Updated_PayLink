package com.paylink.accounts.adapter.out.persistence.repository;

import com.paylink.accounts.adapter.out.persistence.entity.TopUpEntity;
import com.paylink.accounts.domain.enums.TopUpStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopUpJpaRepository extends JpaRepository<TopUpEntity, UUID> {
    List<TopUpEntity> findByWalletIdOrderByCreatedAtDesc(UUID walletId);
    List<TopUpEntity> findByStatus(TopUpStatus status);
}
