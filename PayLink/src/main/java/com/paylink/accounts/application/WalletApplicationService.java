package com.paylink.accounts.application;

import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.TopUp;
import com.paylink.accounts.domain.Wallet;
import com.paylink.accounts.domain.enums.FundingSource;
import com.paylink.accounts.domain.enums.LedgerEntryType;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.exception.InsufficientFundsException;
import com.paylink.accounts.exception.WalletNotFoundException;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.shared.AuditLogService;
import com.paylink.shared.Balances;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Customer-facing wallet use cases. All balances are derived from ledger entries. */
@Service
public class WalletApplicationService {
    private final AccountRepositoryPort accounts;
    private final WalletLedgerPersistencePort persistence;
    private final AuditLogService audit;

    public WalletApplicationService(AccountRepositoryPort accounts,
            WalletLedgerPersistencePort persistence, AuditLogService audit) {
        this.accounts = accounts;
        this.persistence = persistence;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Balances balances(UUID accountId) {
        Wallet wallet = getWallet(accountId);
        return persistence.balances(wallet.id());
    }

    @Transactional(readOnly = true)
    public List<LedgerEntry> history(UUID accountId) {
        Wallet wallet = getWallet(accountId);
        return persistence.ledgerHistory(wallet.id());
    }

    @Transactional
    public TopUp topUp(UUID accountId, FundingSource source, BigDecimal rawAmount, UUID actorId) {
        if (accountId == null || actorId == null) {
            throw new IllegalArgumentException("Wallet owner and X-Actor are required");
        }
        Account owner = accounts.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + accountId));
        Account actor = accounts.findById(actorId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Actor account not found: " + actorId));
        if (!actorId.equals(accountId) && actor.getRole() != Role.AGENT
                && actor.getRole() != Role.ADMIN) {
            throw new IllegalArgumentException("Actor is not allowed to fund this wallet");
        }
        if (source == FundingSource.AGENT_CASH
                && actor.getRole() != Role.AGENT && actor.getRole() != Role.ADMIN) {
            throw new IllegalArgumentException(
                    "Agent cash top-up requires an agent or administrator");
        }
        if (source == FundingSource.SIMULATED_CARD
                && !actorId.equals(accountId) && actor.getRole() != Role.ADMIN) {
            throw new IllegalArgumentException("Card top-up must be initiated by the wallet owner");
        }
        if (source == null || rawAmount == null || rawAmount.signum() <= 0
                || rawAmount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Top-up amount and source are invalid");
        }
        BigDecimal amount = rawAmount.setScale(2, RoundingMode.UNNECESSARY);
        Wallet wallet = persistence.lockWalletByAccountId(accountId)
                .orElseThrow(() -> new WalletNotFoundException(
                        "Wallet not found for account " + accountId));
        Balances current = persistence.balances(wallet.id());
        if (current.available().amount().signum() < 0 || current.held().amount().signum() < 0) {
            throw new InsufficientFundsException("Wallet ledger is inconsistent");
        }
        TopUp pending = persistence.createTopUp(new TopUp(wallet.id(), source, amount));
        LedgerEntry entry = persistence.appendLedgerEntry(new LedgerEntry(wallet.id(), null, null,
                LedgerEntryType.TOPUP, amount, BigDecimal.ZERO.setScale(2), null));
        TopUp completed = persistence.completeTopUp(pending, entry.id());
        audit.recordLedgerEntry(actorId, "WALLET_TOPUP", entry.id(),
                "Wallet topped up by " + amount.toPlainString() + " EGP using " + source.name());
        return completed;
    }

    private Wallet getWallet(UUID accountId) {
        return persistence.findWalletByAccountId(accountId)
                .orElseThrow(() -> new WalletNotFoundException(
                        "Wallet not found for account " + accountId));
    }
}
