package com.paylink.payments.adapter;

import com.paylink.payments.WalletPort;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Wallet on the V1 tables. The balance is the sum of ledger entries. The wallet row is
 * locked while a hold is placed, so two requests cannot spend the same money (hard case 4).
 * Each method is its own short transaction: no lock is kept while the biller is called.
 */
public class JdbcWalletPort implements WalletPort {

    private record ActiveHold(UUID id, UUID walletId, BigDecimal amount) {
    }

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public JdbcWalletPort(JdbcTemplate jdbc, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    @Override
    public boolean placeHold(UUID accountId, UUID paymentId, Money total) {
        Boolean held = tx.execute(status -> {
            List<UUID> wallets = jdbc.queryForList(
                    "SELECT id FROM wallets WHERE account_id = ? FOR UPDATE", UUID.class, accountId);
            if (wallets.isEmpty()) {
                return false;
            }
            UUID walletId = wallets.get(0);
            BigDecimal available = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(available_delta), 0) FROM ledger_entries WHERE wallet_id = ?",
                    BigDecimal.class, walletId);
            if (available.compareTo(total.amount()) < 0) {
                return false;
            }
            jdbc.update("INSERT INTO holds (id, wallet_id, payment_id, amount, status)"
                            + " VALUES (?, ?, ?, ?, 'ACTIVE')",
                    UUID.randomUUID(), walletId, paymentId, total.amount());
            jdbc.update("INSERT INTO ledger_entries (id, wallet_id, payment_id, entry_type,"
                            + " available_delta, held_delta) VALUES (?, ?, ?, 'HOLD', ?, ?)",
                    UUID.randomUUID(), walletId, paymentId, total.amount().negate(), total.amount());
            return true;
        });
        return Boolean.TRUE.equals(held);
    }

    @Override
    public void captureHold(UUID paymentId) {
        finish(paymentId, false);
    }

    @Override
    public void releaseHold(UUID paymentId) {
        finish(paymentId, true);
    }

    /** Closes the active hold of a payment. Calling it twice does nothing the second time. */
    private void finish(UUID paymentId, boolean release) {
        tx.executeWithoutResult(status -> {
            List<ActiveHold> holds = jdbc.query(
                    "SELECT id, wallet_id, amount FROM holds WHERE payment_id = ? AND status = 'ACTIVE'"
                            + " FOR UPDATE",
                    (rs, row) -> new ActiveHold((UUID) rs.getObject(1), (UUID) rs.getObject(2),
                            rs.getBigDecimal(3)),
                    paymentId);
            for (ActiveHold hold : holds) {
                if (release) {
                    jdbc.update("UPDATE holds SET status = 'RELEASED', released_at = CURRENT_TIMESTAMP"
                            + " WHERE id = ?", hold.id());
                } else {
                    jdbc.update("UPDATE holds SET status = 'CAPTURED' WHERE id = ?", hold.id());
                }
                jdbc.update("INSERT INTO ledger_entries (id, wallet_id, payment_id, entry_type,"
                                + " available_delta, held_delta) VALUES (?, ?, ?, ?, ?, ?)",
                        UUID.randomUUID(), hold.walletId(), paymentId,
                        release ? "HOLD_RELEASE" : "DEBIT",
                        release ? hold.amount() : BigDecimal.ZERO, hold.amount().negate());
            }
        });
    }
}