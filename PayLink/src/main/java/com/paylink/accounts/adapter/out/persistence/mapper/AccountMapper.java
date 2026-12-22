package com.paylink.accounts.adapter.out.persistence.mapper;

import com.paylink.accounts.adapter.out.persistence.entity.AccountEntity;
import com.paylink.accounts.domain.Account;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

public final class AccountMapper {

    private AccountMapper() {
    }

    public static AccountEntity toNewEntity(Account account) {
        AccountEntity entity = AccountEntity.create();
        updateEntity(entity, account);
        return entity;
    }

    public static void updateEntity(
            AccountEntity entity,
            Account account) {

        entity.setFullName(account.getFullName());
        entity.setMobileNumber(account.getMobileNumber());
        entity.setEmail(account.getEmail());
        entity.setPasswordHash(account.getPasswordHash());
        entity.setRole(account.getRole());
        entity.setVerificationLevel(account.getVerificationLevel());
        entity.setBlocked(account.isBlocked());
        entity.setBlockedUntil(toLocalDateTime(account.getBlockedUntil()));
        entity.setBlockReason(account.getBlockReason());
    }

    public static Account toDomain(AccountEntity entity) {
        return Account.reconstitute(
                entity.getId(),
                entity.getFullName(),
                entity.getMobileNumber(),
                entity.getEmail(),
                entity.getPasswordHash(),
                entity.getRole(),
                entity.getVerificationLevel(),
                entity.isBlocked(),
                toInstant(entity.getBlockedUntil()),
                entity.getBlockReason(),
                toInstant(entity.getCreatedAt())
        );
    }

    private static LocalDateTime toLocalDateTime(Instant instant) {
        return instant == null
            ? null
            : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant toInstant(LocalDateTime dateTime) {
        return dateTime == null
                ? null
                : dateTime.toInstant(ZoneOffset.UTC);
    }
}
