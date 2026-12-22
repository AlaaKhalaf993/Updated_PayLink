package com.paylink.accounts.adapter.out.persistence.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.paylink.accounts.adapter.out.persistence.entity.AccountEntity;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.VerificationLevel;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class AccountMapperTest {

    @Test
    void toNewEntityShouldMapAllAccountFields() {
        Account account = createAccount();

        AccountEntity entity = AccountMapper.toNewEntity(account);

        assertEquals(account.getFullName(), entity.getFullName());
        assertEquals(account.getMobileNumber(), entity.getMobileNumber());
        assertEquals(account.getEmail(), entity.getEmail());
        assertEquals(account.getPasswordHash(), entity.getPasswordHash());
        assertEquals(account.getRole(), entity.getRole());
        assertEquals(account.getVerificationLevel(), entity.getVerificationLevel());
        assertEquals(account.isBlocked(), entity.isBlocked());

        assertEquals(
                LocalDateTime.ofInstant(account.getBlockedUntil(), ZoneOffset.UTC),
                entity.getBlockedUntil()
        );

        assertEquals(account.getBlockReason(), entity.getBlockReason());
    }

    @Test
    void updateEntityShouldUpdateAccountFields() {
        AccountEntity entity = AccountEntity.create();
        entity.setFullName("Old Name");
        entity.setMobileNumber("01000000000");

        Account account = createAccount();

        AccountMapper.updateEntity(entity, account);

        assertEquals(account.getFullName(), entity.getFullName());
        assertEquals(account.getMobileNumber(), entity.getMobileNumber());
        assertEquals(account.getEmail(), entity.getEmail());
        assertEquals(account.getRole(), entity.getRole());
        assertEquals(account.isBlocked(), entity.isBlocked());
    }

    @Test
    void toDomainShouldMapEntityFields() {
        AccountEntity entity = AccountEntity.create();

        entity.setFullName("Test User");
        entity.setMobileNumber("01012345678");
        entity.setEmail("test@paylink.com");
        entity.setPasswordHash("hashed-password");
        entity.setRole(Role.CUSTOMER);
        entity.setVerificationLevel(VerificationLevel.VERIFIED);
        entity.setBlocked(true);
        entity.setBlockReason("Security review");

        Account account = AccountMapper.toDomain(entity);

        assertEquals("Test User", account.getFullName());
        assertEquals("01012345678", account.getMobileNumber());
        assertEquals("test@paylink.com", account.getEmail());
        assertEquals("hashed-password", account.getPasswordHash());
        assertEquals(Role.CUSTOMER, account.getRole());
        assertEquals(VerificationLevel.VERIFIED, account.getVerificationLevel());
        assertEquals(true, account.isBlocked());
        assertEquals("Security review", account.getBlockReason());

        assertNull(account.getBlockedUntil());
        assertNull(account.getCreatedAt());
        assertNull(account.getId());
    }

    private Account createAccount() {
        Account account = new Account(
                "Test User",
                "01012345678",
                "test@paylink.com",
                "hashed-password",
                Role.CUSTOMER
        );

        account.setVerificationLevel(VerificationLevel.VERIFIED);
        account.setBlocked(true);
        account.setBlockedUntil(Instant.parse("2026-12-14T12:00:00Z"));
        account.setBlockReason("Security review");

        return account;
    }
}
