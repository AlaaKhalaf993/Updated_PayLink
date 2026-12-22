package com.paylink.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.application.AccountApplicationService;
import com.paylink.accounts.application.RefundApplicationService;
import com.paylink.accounts.application.WalletApplicationService;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.FundingSource;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.payments.WalletPort;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Verifies a support-approved refund appends balanced compensating ledger
 * entries.
 */
@SpringBootTest(properties = "paylink.payments.enabled=false")
class RefundApplicationServiceIntegrationTest {
        @Autowired
        private AccountApplicationService accounts;
        @Autowired
        private WalletApplicationService wallets;
        @Autowired
        private RefundApplicationService refunds;
        @Autowired
        private AccountRepositoryPort accountRepository;
        @Autowired
        private WalletPort walletPort;
        @Autowired
        private JdbcTemplate jdbc;

        @Test
        void approvedRefundRestoresCustomerFundsAndReversesServiceIncome() {
                BigDecimal systemFeesBefore = jdbc.queryForObject(
                        "SELECT COALESCE(SUM(available_delta), 0) FROM ledger_entries le "
                                + "JOIN wallets w ON w.id = le.wallet_id WHERE w.wallet_type = 'SYSTEM'",
                        BigDecimal.class);
                String unique = UUID.randomUUID().toString();
                Account admin = accountRepository.save(new Account("Refund Admin", "+209" + suffix(unique),
                        "refund-admin-" + unique + "@paylink.test", "not-used", Role.ADMIN));
                Account customer = accounts.register("Refund Customer", "+208" + suffix(unique),
                        "refund-customer-" + unique + "@paylink.test", "password123".toCharArray(),
                        Role.CUSTOMER, null);
                wallets.topUp(customer.getId(), FundingSource.SIMULATED_CARD,
                        new BigDecimal("200.00"), customer.getId());

                UUID paymentId = createPayment(customer.getId(), new BigDecimal("100.00"),
                        new BigDecimal("2.50"));
                assertThat(walletPort.placeHold(customer.getId(), paymentId, Money.of("102.50"))).isTrue();
                jdbc.update("UPDATE payments SET status = 'COMPLETED' WHERE id = ?", paymentId);
                walletPort.captureHold(paymentId);

                assertThat(wallets.balances(customer.getId()).available().amount())
                        .isEqualByComparingTo("97.50");
                RefundApplicationService.RefundView requested = refunds.request(paymentId,
                        customer.getId(), "Biller confirmed an incorrect amount");
                RefundApplicationService.RefundView approved = refunds.approve(requested.id(),
                        admin.getId(), "Refund approved after review");
                assertThat(approved.status()).isEqualTo("APPROVED");
                assertThat(wallets.balances(customer.getId()).available().amount())
                        .isEqualByComparingTo("200.00");
                assertThat(wallets.balances(customer.getId()).held().amount())
                        .isEqualByComparingTo("0.00");
                BigDecimal systemFees = jdbc.queryForObject(
                        "SELECT COALESCE(SUM(available_delta), 0) FROM ledger_entries le "
                                + "JOIN wallets w ON w.id = le.wallet_id WHERE w.wallet_type = 'SYSTEM'",
                        BigDecimal.class);
                assertThat(systemFees.subtract(systemFeesBefore)).isEqualByComparingTo("0.00");
                Integer reversalsLinked = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM ledger_entries WHERE refund_request_id = ? "
                                + "AND entry_type = 'REVERSAL'",
                        Integer.class, requested.id());
                assertThat(reversalsLinked).isEqualTo(2);
                String paymentStatus = jdbc.queryForObject(
                        "SELECT status FROM payments WHERE id = ?", String.class, paymentId);
                assertThat(paymentStatus).isEqualTo("COMPLETED");
        }

        private UUID createPayment(UUID customerId, BigDecimal amount, BigDecimal fee) {
                UUID paymentId = UUID.randomUUID();
                UUID walletId = jdbc.queryForObject("SELECT id FROM wallets WHERE account_id = ?",
                        UUID.class, customerId);
                jdbc.update("INSERT INTO payments (id, reference, customer_account_id, wallet_id, "
                                + "biller_service_id, biller_account_ref, idempotency_key, amount, "
                                + "fee_amount, total_amount, status) VALUES (?, ?, ?, ?, "
                                + "(SELECT id FROM biller_services WHERE code = 'ELECTRICITY'), "
                                + "?, ?, ?, ?, ?, 'INITIATED')",
                        paymentId, "REFUND-" + paymentId, customerId, walletId,
                        "meter-" + paymentId, "refund-idem-" + paymentId,
                        amount, fee, amount.add(fee));
                return paymentId;
        }

        private static String suffix(String value) {
                return value.replace("-", "").substring(0, 9);
        }
}
