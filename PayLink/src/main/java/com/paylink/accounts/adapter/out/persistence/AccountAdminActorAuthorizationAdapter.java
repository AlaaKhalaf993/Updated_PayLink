package com.paylink.accounts.adapter.out.persistence;

import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.shared.AdminActorAuthorizationPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Checks administrator privileges against persisted account roles. */
@Component
public class AccountAdminActorAuthorizationAdapter implements AdminActorAuthorizationPort {

    private final AccountRepositoryPort accounts;

    public AccountAdminActorAuthorizationAdapter(AccountRepositoryPort accounts) {
        this.accounts = accounts;
    }

    @Override
    public boolean isAdministrator(UUID actorId) {
        return actorId != null && accounts.findById(actorId)
                .map(account -> account.getRole() == Role.ADMIN)
                .orElse(false);
    }
}
