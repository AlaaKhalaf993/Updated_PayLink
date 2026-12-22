package com.paylink.fees;

import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.Wallet;
import com.paylink.accounts.domain.enums.LedgerEntryType;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.shared.AuditLogService;
import com.paylink.shared.PaymentEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Credits an agent's wallet exactly once after a payment-completed event. */
@Component
public class AgentCommissionEventListener {
        private final JdbcTemplate jdbc;
        private final WalletLedgerPersistencePort wallets;
        private final AuditLogService audit;
        private final BigDecimal commissionRate;

        public AgentCommissionEventListener(JdbcTemplate jdbc,
                        WalletLedgerPersistencePort wallets, AuditLogService audit,
                        @Value("${paylink.fees.commission-rate:0.40}") BigDecimal commissionRate) {
                this.jdbc = jdbc;
                this.wallets = wallets;
                this.audit = audit;
                this.commissionRate = commissionRate;
        }

        @EventListener
        @Transactional
        public void onPaymentEvent(PaymentEvent event) {
                if (!"COMPLETED".equals(event.newStatus())) {
                        return;
                }
                // Serializes duplicate completion events for the same payment.
                jdbc.queryForObject("SELECT id FROM payments WHERE id = ? FOR UPDATE", UUID.class,
                                event.paymentId());
                List<AgentPayment> eligible = jdbc.query(
                                "SELECT agent_account_id, fee_amount FROM payments WHERE id = ?",
                                (rs, row) -> new AgentPayment(rs.getObject(1, UUID.class), rs.getBigDecimal(2)),
                                event.paymentId());
                if (eligible.isEmpty() || eligible.get(0).agentAccountId() == null) {
                        return;
                }
                AgentPayment payment = eligible.get(0);
                Integer exists = jdbc.queryForObject(
                                "SELECT COUNT(*) FROM commissions WHERE payment_id = ?",
                                Integer.class, event.paymentId());
                if (exists != null && exists > 0) {
                        return;
                }
                BigDecimal commission = payment.feeAmount().multiply(commissionRate)
                                .setScale(2, RoundingMode.HALF_UP);
                if (commission.signum() <= 0) {
                        return;
                }
                Wallet agentWallet = wallets.lockWalletByAccountId(payment.agentAccountId())
                                .orElseThrow(() -> new IllegalStateException("Agent wallet is missing"));
                UUID commissionId = UUID.randomUUID();
                jdbc.update("INSERT INTO commissions (id, payment_id, agent_account_id, amount) "
                                + "VALUES (?, ?, ?, ?)", commissionId, event.paymentId(),
                                payment.agentAccountId(), commission);
                LedgerEntry entry = wallets.appendLedgerEntry(new LedgerEntry(agentWallet.id(),
                                event.paymentId(), null, LedgerEntryType.COMMISSION, commission,
                                BigDecimal.ZERO.setScale(2), null));
                jdbc.update("UPDATE commissions SET ledger_entry_id = ? WHERE id = ?",
                                entry.id(), commissionId);
                audit.recordLedgerEntry(payment.agentAccountId(), "AGENT_COMMISSION_CREDITED",
                                entry.id(), commissionRate.movePointRight(2).stripTrailingZeros().toPlainString()
                                                + "% agent commission for completed payment " + event.paymentId());
        }

        private record AgentPayment(UUID agentAccountId, BigDecimal feeAmount) {
        }
}
