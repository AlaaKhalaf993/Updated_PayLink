package com.paylink.accounts.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.VerificationLevel;
import com.paylink.accounts.exception.AccountNotFoundException;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AccountPersistenceAdapterTest {

    @Autowired
    private AccountPersistenceAdapter adapter;

    @Test
    void savesAccountAndGeneratesIdAndCreatedAt() {
        Account account = createAccount();

        Account saved = adapter.save(account);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getFullName()).isEqualTo(account.getFullName());
        assertThat(saved.getVerificationLevel()).isNotNull();
    }

    @Test
    void findsAccountByIdMobileNumberAndEmail() {
        Account saved = adapter.save(createAccount());

        assertThat(adapter.findById(saved.getId()))
                .isPresent()
                .get()
                .extracting(Account::getEmail)
                .isEqualTo(saved.getEmail());

        assertThat(adapter.findByMobileNumber(saved.getMobileNumber()))
                .isPresent()
                .get()
                .extracting(Account::getId)
                .isEqualTo(saved.getId());

        assertThat(adapter.findByEmail(saved.getEmail()))
                .isPresent()
                .get()
                .extracting(Account::getId)
                .isEqualTo(saved.getId());
    }

    @Test
    void checksIfMobileNumberAndEmailExist() {
        Account saved = adapter.save(createAccount());

        assertThat(adapter.existsByMobileNumber(saved.getMobileNumber())).isTrue();
        assertThat(adapter.existsByEmail(saved.getEmail())).isTrue();

        assertThat(adapter.existsByMobileNumber("+20000000000")).isFalse();
        assertThat(adapter.existsByEmail("missing@paylink.test")).isFalse();
    }

    @Test
    void updatesAccountWithoutChangingItsIdOrCreatedAt() {
        Account saved = adapter.save(createAccount());

        UUID originalId = saved.getId();
        var originalCreatedAt = saved.getCreatedAt();

        saved.setFullName("Updated Test User");
        saved.setBlocked(true);
        saved.setBlockReason("Security review");

        Account updated = adapter.save(saved);

        assertThat(updated.getId()).isEqualTo(originalId);

        assertThat(Duration.between(
                originalCreatedAt,
                updated.getCreatedAt()).abs())
                .isLessThanOrEqualTo(Duration.ofNanos(1_000));

        assertThat(updated.getFullName()).isEqualTo("Updated Test User");
        assertThat(updated.isBlocked()).isTrue();
        assertThat(updated.getBlockReason()).isEqualTo("Security review");
    }

    @Test
    void throwsExceptionWhenUpdatingNonExistingAccount() {
        Account account = Account.reconstitute(
            UUID.randomUUID(),
            "Test User",
            "+201012345678",
            "missing-" + UUID.randomUUID() + "@paylink.test",
            "hashed-password",
            Role.CUSTOMER,
            VerificationLevel.BASIC,
            false,
            null,
            null,
            null
        );

        assertThatThrownBy(() -> adapter.save(account))
            .isInstanceOf(AccountNotFoundException.class);
    }

    private Account createAccount() {
        String uniqueId = UUID.randomUUID().toString();

        return new Account(
                "Test User",
                "+20" + uniqueId.substring(0, 10),
                "test-" + uniqueId + "@paylink.test",
                "hashed-password",
                Role.CUSTOMER
        );
    }
}
