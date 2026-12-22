package com.paylink.accounts.application;

import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.Wallet;
import com.paylink.accounts.domain.enums.LedgerEntryType;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.exception.AccountNotFoundException;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.shared.AuditLogService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refund-request workflow and compensating ledger entries (FR-27, when enabled
 * by support).
 */
@Service
public class RefundApplicationService {
        public record RefundView(UUID id, UUID paymentId, UUID requestedByAccountId,
                        String status, String reason, String decisionReason) {
        }

        private record PaymentData(UUID customerId, UUID walletId, BigDecimal amount,
                        BigDecimal fee, String status) {
        }

        private record CommissionData(UUID agentId, BigDecimal amount, UUID ledgerEntryId) {
        }

        private final JdbcTemplate jdbc;
        private final AccountRepositoryPort accounts;
        private final WalletLedgerPersistencePort wallets;
        private final AuditLogService audit;

        public RefundApplicationService(JdbcTemplate jdbc, AccountRepositoryPort accounts,
                        WalletLedgerPersistencePort wallets, AuditLogService audit) {
                this.jdbc = jdbc;
                this.accounts = accounts;
                this.wallets = wallets;
                this.audit = audit;
        }

        @Transactional
        public RefundView request(UUID paymentId, UUID requesterId, String reason) {
                if (reason == null || reason.isBlank()) {
                        throw new IllegalArgumentException("Refund reason is required");
                }
                PaymentData payment = lockPayment(paymentId);
                if (!payment.customerId().equals(requesterId)) {
                        throw new IllegalArgumentException(
                                        "Only the customer who paid can request this refund");
                }
                if (!"COMPLETED".equals(payment.status())) {
                        throw new IllegalStateException("Only a completed payment can be refunded");
                }
                Integer existing = jdbc.queryForObject(
                                "SELECT COUNT(*) FROM refund_requests WHERE payment_id = ? "
                                                + "AND status IN ('PENDING', 'APPROVED')",
                                Integer.class, paymentId);
                if (existing != null && existing > 0) {
                        throw new IllegalStateException(
                                        "A refund is already pending or approved for this payment");
                }
                UUID id = UUID.randomUUID();
                jdbc.update("INSERT INTO refund_requests (id, payment_id, requested_by_account_id, "
                                + "reason, status) VALUES (?, ?, ?, ?, 'PENDING')",
                                id, paymentId, requesterId, reason);
                audit.record(requesterId, "REFUND_REQUESTED", "REFUND_REQUEST", id, reason);
                return findRefund(id);
        }

        @Transactional
        public RefundView approve(UUID refundRequestId, UUID supportActorId, String decisionReason) {
                requireSupport(supportActorId);
                if (decisionReason == null || decisionReason.isBlank()) {
                        throw new IllegalArgumentException("A refund decision reason is required");
                }
                RefundRequest request = jdbc.query(
                                "SELECT id, payment_id, requested_by_account_id, status, reason "
                                                + "FROM refund_requests WHERE id = ? FOR UPDATE",
                                (rs, row) -> new RefundRequest(rs.getObject(1, UUID.class),
                                                rs.getObject(2, UUID.class), rs.getObject(3, UUID.class),
                                                rs.getString(4), rs.getString(5)),
                                refundRequestId)
                                .stream().findFirst().orElseThrow(() -> new IllegalArgumentException(
                                                "Refund request not found: " + refundRequestId));
                if (!"PENDING".equals(request.status())) {
                        throw new IllegalStateException("Refund request is no longer pending");
                }
                PaymentData payment = lockPayment(request.paymentId());
                if (!"COMPLETED".equals(payment.status())) {
                        throw new IllegalStateException("Only a completed payment can be refunded");
                }
                Integer approved = jdbc.queryForObject(
                                "SELECT COUNT(*) FROM refund_requests WHERE payment_id = ? AND status = 'APPROVED'",
                                Integer.class, request.paymentId());
                if (approved != null && approved > 0) {
                        throw new IllegalStateException("Payment was already refunded");
                }

                Integer capturedHolds = jdbc.queryForObject(
                                "SELECT COUNT(*) FROM holds WHERE payment_id = ? AND status = 'CAPTURED'",
                                Integer.class, request.paymentId());
                if (capturedHolds == null || capturedHolds != 1) {
                        throw new IllegalStateException("Completed payment has no uniquely captured hold");
                }
                UUID originalHoldId = jdbc.query(
                                "SELECT id FROM ledger_entries WHERE payment_id = ? AND entry_type = 'HOLD' "
                                                + "ORDER BY created_at DESC",
                                (rs, row) -> rs.getObject(1, UUID.class), request.paymentId())
                                .stream().findFirst().orElseThrow(() -> new IllegalStateException(
                                                "Original payment hold is missing from the ledger"));
                BigDecimal total = payment.amount().add(payment.fee()).setScale(2);
                LedgerEntry customerReversal = wallets.appendLedgerEntry(new LedgerEntry(payment.walletId(),
                                request.paymentId(), request.id(), LedgerEntryType.REVERSAL, total,
                                BigDecimal.ZERO.setScale(2), originalHoldId));
                audit.recordLedgerEntry(supportActorId, "CUSTOMER_PAYMENT_REFUNDED",
                                customerReversal.id(), "Refund approved for payment " + request.paymentId());

                reverseServiceFee(request.id(), request.paymentId(), supportActorId);
                reverseAgentCommission(request.id(), request.paymentId(), supportActorId);
                jdbc.update("UPDATE refund_requests SET status = 'APPROVED', decided_by_account_id = ?, "
                                + "decision_reason = ?, decided_at = CURRENT_TIMESTAMP WHERE id = ?",
                                supportActorId, decisionReason, refundRequestId);
                audit.record(supportActorId, "REFUND_APPROVED", "REFUND_REQUEST", refundRequestId,
                                decisionReason);
                return findRefund(refundRequestId);
        }

        @Transactional
        public RefundView reject(UUID refundRequestId, UUID supportActorId, String decisionReason) {
                requireSupport(supportActorId);
                if (decisionReason == null || decisionReason.isBlank()) {
                        throw new IllegalArgumentException("A refund decision reason is required");
                }
                List<String> status = jdbc.query(
                                "SELECT status FROM refund_requests WHERE id = ? FOR UPDATE",
                                (rs, row) -> rs.getString(1), refundRequestId);
                if (status.isEmpty()) {
                        throw new IllegalArgumentException("Refund request not found: " + refundRequestId);
                }
                if (!"PENDING".equals(status.get(0))) {
                        throw new IllegalStateException("Refund request is no longer pending");
                }
                jdbc.update("UPDATE refund_requests SET status = 'REJECTED', decided_by_account_id = ?, "
                                + "decision_reason = ?, decided_at = CURRENT_TIMESTAMP WHERE id = ?",
                                supportActorId, decisionReason, refundRequestId);
                audit.record(supportActorId, "REFUND_REJECTED", "REFUND_REQUEST", refundRequestId,
                                decisionReason);
                return findRefund(refundRequestId);
        }

        private void reverseServiceFee(UUID refundRequestId, UUID paymentId, UUID actorId) {
                List<LedgerSource> sources = jdbc.query(
                                "SELECT wallet_id, id, available_delta FROM ledger_entries "
                                                + "WHERE payment_id = ? AND entry_type = 'FEE_INCOME'",
                                (rs, row) -> new LedgerSource(rs.getObject(1, UUID.class),
                                                rs.getObject(2, UUID.class), rs.getBigDecimal(3)),
                                paymentId);
                for (LedgerSource source : sources) {
                        LedgerEntry reversal = wallets.appendLedgerEntry(new LedgerEntry(source.walletId(),
                                        paymentId, refundRequestId, LedgerEntryType.REVERSAL, source.amount().negate(),
                                        BigDecimal.ZERO.setScale(2), source.entryId()));
                        audit.recordLedgerEntry(actorId, "SERVICE_FEE_REVERSED", reversal.id(),
                                        "Service fee reversed for refunded payment " + paymentId);
                }
        }

        private void reverseAgentCommission(UUID refundRequestId, UUID paymentId, UUID actorId) {
                List<CommissionData> commissions = jdbc.query(
                                "SELECT agent_account_id, amount, ledger_entry_id "
                                                + "FROM commissions WHERE payment_id = ?",
                                (rs, row) -> new CommissionData(rs.getObject(1, UUID.class), rs.getBigDecimal(2),
                                                rs.getObject(3, UUID.class)),
                                paymentId);
                for (CommissionData commission : commissions) {
                        if (commission.ledgerEntryId() == null) {
                                continue;
                        }
                        Wallet agentWallet = wallets.findWalletByAccountId(commission.agentId())
                                        .orElseThrow(() -> new IllegalStateException("Agent wallet is missing"));
                        LedgerEntry reversal = wallets.appendLedgerEntry(new LedgerEntry(agentWallet.id(),
                                        paymentId, refundRequestId, LedgerEntryType.REVERSAL,
                                        commission.amount().negate(),
                                        BigDecimal.ZERO.setScale(2), commission.ledgerEntryId()));
                        audit.recordLedgerEntry(actorId, "AGENT_COMMISSION_REVERSED", reversal.id(),
                                        "Commission reversed for refunded payment " + paymentId);
                }
        }

        private PaymentData lockPayment(UUID paymentId) {
                return jdbc.query("SELECT customer_account_id, wallet_id, amount, fee_amount, status "
                                + "FROM payments WHERE id = ? FOR UPDATE",
                                (rs, row) -> new PaymentData(rs.getObject(1, UUID.class),
                                                rs.getObject(2, UUID.class), rs.getBigDecimal(3),
                                                rs.getBigDecimal(4), rs.getString(5)),
                                paymentId)
                                .stream().findFirst()
                                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentId));
        }

        private RefundView findRefund(UUID id) {
                return jdbc.query("SELECT id, payment_id, requested_by_account_id, status, reason, "
                                + "decision_reason FROM refund_requests WHERE id = ?",
                                (rs, row) -> new RefundView(rs.getObject(1, UUID.class),
                                                rs.getObject(2, UUID.class), rs.getObject(3, UUID.class),
                                                rs.getString(4), rs.getString(5), rs.getString(6)),
                                id)
                                .stream().findFirst().orElseThrow();
        }

        private void requireSupport(UUID actorId) {
                Account actor = accounts.findById(actorId)
                                .orElseThrow(() -> new AccountNotFoundException("Support account not found"));
                if (actor.getRole() != Role.SUPPORT && actor.getRole() != Role.ADMIN) {
                        throw new IllegalArgumentException(
                                        "Only support staff or administrators can decide refunds");
                }
        }

        private record RefundRequest(UUID id, UUID paymentId, UUID requesterId,
                        String status, String reason) {
        }

        private record LedgerSource(UUID walletId, UUID entryId, BigDecimal amount) {
        }
}
