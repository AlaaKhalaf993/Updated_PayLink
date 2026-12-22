package com.paylink.accounts.application;

import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.VerificationLevel;
import com.paylink.accounts.domain.enums.WalletType;
import com.paylink.accounts.exception.AccountNotFoundException;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.shared.AuditLogService;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Application use cases for customer and agent accounts. */
@Service
public class AccountApplicationService {
    private final AccountRepositoryPort accounts;
    private final WalletLedgerPersistencePort walletLedger;
    private final AuditLogService audit;
    private final PasswordHasher passwordHasher;

    public AccountApplicationService(AccountRepositoryPort accounts,
            WalletLedgerPersistencePort walletLedger, AuditLogService audit) {
        this.accounts = accounts;
        this.walletLedger = walletLedger;
        this.audit = audit;
        this.passwordHasher = new PasswordHasher();
    }

    @Transactional
    public Account register(String fullName, String mobileNumber, String email,
            char[] password, Role role, UUID actorId) {
        if (fullName == null || fullName.isBlank() || mobileNumber == null
                || mobileNumber.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("Name, mobile number and email are required");
        }
        if (role != Role.CUSTOMER && role != Role.AGENT) {
            throw new IllegalArgumentException(
                    "Only customer and agent accounts can be registered");
        }
        if (accounts.existsByMobileNumber(mobileNumber)) {
            throw new IllegalArgumentException("Mobile number is already registered");
        }
        if (accounts.existsByEmail(email)) {
            throw new IllegalArgumentException("Email is already registered");
        }
        if (role == Role.AGENT) {
            requireAdmin(actorId);
        } else if (actorId != null && requireActor(actorId).getRole() != Role.ADMIN) {
            throw new IllegalArgumentException(
                    "Only an administrator can register another customer");
        }
        String passwordHash;
        try {
            passwordHash = passwordHasher.hash(password);
        } finally {
            Arrays.fill(password, '\0');
        }
        Account saved = accounts.save(
                new Account(fullName, mobileNumber, email, passwordHash, role));
        WalletType walletType = role == Role.AGENT ? WalletType.AGENT : WalletType.CUSTOMER;
        walletLedger.createWallet(saved.getId(), walletType);
        UUID auditActor = actorId == null ? saved.getId() : requireActor(actorId).getId();
        audit.record(auditActor, "ACCOUNT_REGISTERED", "ACCOUNT", saved.getId(),
                "Account registered with role " + role.name());
        return saved;
    }

    @Transactional(readOnly = true)
    public Account get(UUID accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountId));
    }

    @Transactional
    public Account upgradeVerification(UUID accountId, VerificationLevel level, UUID actorId) {
        requireAdmin(actorId);
        Account account = get(accountId);
        if (level == null) {
            throw new IllegalArgumentException("Verification level is required");
        }
        account.setVerificationLevel(level);
        Account saved = accounts.save(account);
        audit.record(actorId, "ACCOUNT_VERIFICATION_CHANGED", "ACCOUNT", accountId,
                "Verification changed to " + level.name());
        return saved;
    }

    @Transactional
    public Account block(UUID accountId, String reason, Instant until, UUID actorId) {
        requireSupportOrAdmin(actorId);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A block reason is required");
        }
        Account account = get(accountId);
        account.setBlocked(true);
        account.setBlockedUntil(until);
        account.setBlockReason(reason);
        Account saved = accounts.save(account);
        audit.record(actorId, "ACCOUNT_BLOCKED", "ACCOUNT", accountId, reason);
        return saved;
    }

    @Transactional
    public Account unblock(UUID accountId, UUID actorId) {
        requireSupportOrAdmin(actorId);
        Account account = get(accountId);
        account.setBlocked(false);
        account.setBlockedUntil(null);
        account.setBlockReason(null);
        Account saved = accounts.save(account);
        audit.record(actorId, "ACCOUNT_UNBLOCKED", "ACCOUNT", accountId,
                "Account unblocked by administrator");
        return saved;
    }

    public Account requireActor(UUID actorId) {
        if (actorId == null) {
            throw new IllegalArgumentException("X-Actor header is required");
        }
        return get(actorId);
    }

    private Account requireAdmin(UUID actorId) {
        Account actor = requireActor(actorId);
        if (actor.getRole() != Role.ADMIN) {
            throw new IllegalArgumentException("Only an administrator can perform this action");
        }
        return actor;
    }

    private Account requireSupportOrAdmin(UUID actorId) {
        Account actor = requireActor(actorId);
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPPORT) {
            throw new IllegalArgumentException(
                    "Only support staff or administrators can perform this action");
        }
        return actor;
    }
}
