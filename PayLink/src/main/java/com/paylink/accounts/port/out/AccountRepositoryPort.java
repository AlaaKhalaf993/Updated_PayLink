package com.paylink.accounts.port.out;

import com.paylink.accounts.domain.Account;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound port for account persistence operations.
 */
public interface AccountRepositoryPort {

    Account save(Account account);

    Optional<Account> findById(UUID id);

    Optional<Account> findByMobileNumber(String mobileNumber);

    Optional<Account> findByEmail(String email);

    boolean existsByMobileNumber(String mobileNumber);

    boolean existsByEmail(String email);
}
