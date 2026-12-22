package com.paylink.accounts.adapter.out.persistence;

import com.paylink.accounts.adapter.out.persistence.entity.AccountEntity;
import com.paylink.accounts.adapter.out.persistence.mapper.AccountMapper;
import com.paylink.accounts.adapter.out.persistence.repository.AccountJpaRepository;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.exception.AccountNotFoundException;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class AccountPersistenceAdapter implements AccountRepositoryPort {

    private final AccountJpaRepository jpaRepository;

    public AccountPersistenceAdapter(AccountJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public Account save(Account account) {
        AccountEntity entity;

        if (account.getId() == null) {
            entity = AccountMapper.toNewEntity(account);
        } else {
            entity = jpaRepository.findById(account.getId())
                    .orElseThrow(() -> new AccountNotFoundException(
                        "Account does not exist: " + account.getId()
                    ));

            AccountMapper.updateEntity(entity, account);
        }

        AccountEntity saved = jpaRepository.save(entity);
        return AccountMapper.toDomain(saved);
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return jpaRepository.findById(id)
                .map(AccountMapper::toDomain);
    }

    @Override
    public Optional<Account> findByMobileNumber(String mobileNumber) {
        return jpaRepository.findByMobileNumber(mobileNumber)
                .map(AccountMapper::toDomain);
    }

    @Override
    public Optional<Account> findByEmail(String email) {
        return jpaRepository.findByEmail(email)
                .map(AccountMapper::toDomain);
    }

    @Override
    public boolean existsByMobileNumber(String mobileNumber) {
        return jpaRepository.existsByMobileNumber(mobileNumber);
    }

    @Override
    public boolean existsByEmail(String email) {
        return jpaRepository.existsByEmail(email);
    }
}
