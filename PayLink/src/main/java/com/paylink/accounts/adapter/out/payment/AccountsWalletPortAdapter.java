package com.paylink.accounts.adapter.out.payment;

import com.paylink.accounts.domain.Hold;
import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.Wallet;
import com.paylink.accounts.domain.enums.HoldStatus;
import com.paylink.accounts.domain.enums.LedgerEntryType;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.payments.WalletPort;
import com.paylink.shared.AuditLogService;
import com.paylink.shared.Balances;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Implements the Payments-to-Accounts port using ledger-backed wallet operations. */
@Component
public class AccountsWalletPortAdapter implements WalletPort {
    private final WalletLedgerPersistencePort persistence;
    private final AuditLogService audit;
    private final JdbcTemplate jdbc;

    public AccountsWalletPortAdapter(WalletLedgerPersistencePort persistence,
            AuditLogService audit, JdbcTemplate jdbc) {
        this.persistence = persistence;
        this.audit = audit;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public boolean placeHold(UUID accountId, UUID paymentId, Money total) {
        if (accountId == null || paymentId == null || total == null
                || total.amount().signum() <= 0) {
            throw new IllegalArgumentException("Account, payment and positive amount are required");
        }
        Wallet wallet = persistence.lockWalletByAccountId(accountId).orElse(null);
        if (wallet == null) {
            return false;
        }
        Optional<Hold> prior = persistence.findHoldByPaymentId(paymentId);
        if (prior.isPresent()) {
            Hold existing = prior.get();
            return existing.status() == HoldStatus.ACTIVE
                    && existing.walletId().equals(wallet.id())
                    && existing.amount().compareTo(total.amount()) == 0;
        }
        Balances balances = persistence.balances(wallet.id());
        if (balances.available().amount().compareTo(total.amount()) < 0) {
            return false;
        }
        Hold hold = persistence.createHold(new Hold(wallet.id(), paymentId, total.amount()));
        LedgerEntry entry = persistence.appendLedgerEntry(new LedgerEntry(wallet.id(), paymentId,
                null, LedgerEntryType.HOLD, total.amount().negate(), total.amount(), null));
        audit.recordLedgerEntry(accountId, "WALLET_HOLD_PLACED", entry.id(),
                "Funds held for payment " + paymentId);
        return hold.status() == HoldStatus.ACTIVE;
    }

    @Override
    @Transactional
    public void captureHold(UUID paymentId) {
        closeHold(paymentId, false);
    }

    @Override
    @Transactional
    public void releaseHold(UUID paymentId) {
        closeHold(paymentId, true);
    }

    private void closeHold(UUID paymentId, boolean release) {
        Optional<Hold> locked = persistence.lockActiveHold(paymentId);
        if (locked.isEmpty()) {
            return;
        }
        Hold hold = locked.get();
        UUID actorId = paymentActor(paymentId);
        HoldStatus target = release ? HoldStatus.RELEASED : HoldStatus.CAPTURED;
        persistence.updateHold(hold, target);
        BigDecimal availableDelta = release ? hold.amount() : BigDecimal.ZERO.setScale(2);
        LedgerEntry entry = persistence.appendLedgerEntry(new LedgerEntry(hold.walletId(),
                paymentId, null, release ? LedgerEntryType.HOLD_RELEASE : LedgerEntryType.DEBIT,
                availableDelta, hold.amount().negate(), null));
        audit.recordLedgerEntry(actorId, release ? "WALLET_HOLD_RELEASED" : "WALLET_HOLD_CAPTURED",
                entry.id(), (release ? "Released" : "Captured") + " hold for payment " + paymentId);
        if (!release) {
            creditServiceFee(paymentId, actorId);
        }
    }

    private void creditServiceFee(UUID paymentId, UUID actorId) {
        BigDecimal fee = jdbc.queryForObject(
                "SELECT fee_amount FROM payments WHERE id = ?", BigDecimal.class, paymentId);
        if (fee == null || fee.signum() == 0) {
            return;
        }
        Wallet systemWallet = persistence.findSystemWallet()
                .orElseThrow(() -> new IllegalStateException("SYSTEM wallet is missing"));
        LedgerEntry feeEntry = persistence.appendLedgerEntry(new LedgerEntry(systemWallet.id(),
                paymentId, null, LedgerEntryType.FEE_INCOME, fee,
                BigDecimal.ZERO.setScale(2), null));
        audit.recordLedgerEntry(actorId, "SERVICE_FEE_CREDITED", feeEntry.id(),
                "Service fee credited for completed payment " + paymentId);
    }

    private UUID paymentActor(UUID paymentId) {
        return jdbc.queryForObject(
                "SELECT customer_account_id FROM payments WHERE id = ?", UUID.class, paymentId);
    }
}
