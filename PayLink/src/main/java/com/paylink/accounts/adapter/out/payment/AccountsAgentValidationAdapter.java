package com.paylink.accounts.adapter.out.payment;

import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.payments.AgentValidationPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Exposes agent eligibility to Payments through its declared outbound port. */
@Component
public class AccountsAgentValidationAdapter implements AgentValidationPort {

    private final AccountRepositoryPort accounts;

    public AccountsAgentValidationAdapter(AccountRepositoryPort accounts) {
        this.accounts = accounts;
    }

    @Override
    public boolean isAgent(UUID accountId) {
        return accountId != null && accounts.findById(accountId)
                .map(account -> account.getRole() == Role.AGENT)
                .orElse(false);
    }
}
