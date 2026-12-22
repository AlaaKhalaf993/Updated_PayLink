package com.paylink.accounts.adapter.out.contacts;

import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.shared.AccountContacts;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Accounts answers the contact question, so notifications never imports accounts. */
@Component
public class AccountsContactAdapter implements AccountContacts {

    private final AccountRepositoryPort accounts;

    public AccountsContactAdapter(AccountRepositoryPort accounts) {
        this.accounts = accounts;
    }

    @Override
    public Optional<String> mobileNumber(UUID accountId) {
        return accounts.findById(accountId).map(account -> account.getMobileNumber());
    }

    @Override
    public Optional<String> email(UUID accountId) {
        return accounts.findById(accountId).map(account -> account.getEmail());
    }
}
