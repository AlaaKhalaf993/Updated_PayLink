package com.paylink.accounts.adapter.out.persistence.repository;

import com.paylink.accounts.adapter.out.persistence.entity.AccountEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountJpaRepository
        extends JpaRepository<AccountEntity, UUID> {

    Optional<AccountEntity> findByMobileNumber(String mobileNumber);

    Optional<AccountEntity> findByEmail(String email);

    boolean existsByMobileNumber(String mobileNumber);

    boolean existsByEmail(String email);
}
