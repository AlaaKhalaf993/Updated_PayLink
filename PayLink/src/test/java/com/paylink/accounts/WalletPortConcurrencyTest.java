package com.paylink.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.application.AccountApplicationService;
import com.paylink.accounts.application.WalletApplicationService;
import com.paylink.accounts.domain.enums.FundingSource;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.VerificationLevel;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.payments.WalletPort;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** Integration test for hard case 4: concurrent payments cannot overspend one wallet. */
@SpringBootTest(properties = "paylink.payments.enabled=false")
class WalletPortConcurrencyTest {
    @Autowired
    private AccountApplicationService accounts;
    @Autowired
    private WalletApplicationService walletService;
    @Autowired
    private WalletLedgerPersistencePort persistence;
    @Autowired
    private WalletPort walletPort;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void twoSimultaneousHoldsCannotSpendTheSameBalanceTwice() throws Exception {
        String unique = UUID.randomUUID().toString();
        var owner = accounts.register("Concurrency Test", "+20" + unique.substring(0, 10),
                "concurrency-" + unique + "@paylink.test", "password123".toCharArray(),
                Role.CUSTOMER, null);
        assertThat(owner.getVerificationLevel()).isEqualTo(VerificationLevel.BASIC);
        walletService.topUp(owner.getId(), FundingSource.SIMULATED_CARD,
                new BigDecimal("100.00"), owner.getId());

        UUID firstPayment = insertInitiatedPayment(owner.getId(), "78.00", "2.00");
        UUID secondPayment = insertInitiatedPayment(owner.getId(), "78.00", "2.00");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = executor.submit(() -> placeHold(owner.getId(), firstPayment,
                    ready, start));
            Future<Boolean> second = executor.submit(() -> placeHold(owner.getId(), secondPayment,
                    ready, start));
            ready.await();
            start.countDown();

            boolean firstHeld = first.get();
            boolean secondHeld = second.get();
            assertThat((firstHeld ? 1 : 0) + (secondHeld ? 1 : 0)).isEqualTo(1);

            var balance = walletService.balances(owner.getId());
            assertThat(balance.available().amount()).isEqualByComparingTo("20.00");
            assertThat(balance.held().amount()).isEqualByComparingTo("80.00");
            assertThat(balance.available().amount()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
            assertThat(balance.held().amount()).isGreaterThanOrEqualTo(BigDecimal.ZERO);

            UUID heldPayment = firstHeld ? firstPayment : secondPayment;
            assertThat(walletPort.placeHold(owner.getId(), heldPayment, Money.of("80.00")))
                    .isTrue();
            Integer holdRows = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM holds WHERE payment_id = ?", Integer.class, heldPayment);
            Integer holdLedgerRows = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ledger_entries WHERE payment_id = ? "
                            + "AND entry_type = 'HOLD'", Integer.class, heldPayment);
            assertThat(holdRows).isEqualTo(1);
            assertThat(holdLedgerRows).isEqualTo(1);

            walletPort.captureHold(heldPayment);
            walletPort.captureHold(heldPayment);
            var afterCapture = walletService.balances(owner.getId());
            assertThat(afterCapture.available().amount()).isEqualByComparingTo("20.00");
            assertThat(afterCapture.held().amount()).isEqualByComparingTo("0.00");

            BigDecimal systemAvailable = persistence.balances(persistence.findSystemWallet()
                    .orElseThrow().id()).available().amount();
            assertThat(systemAvailable).isGreaterThanOrEqualTo(new BigDecimal("2.00"));
            Integer debitRows = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ledger_entries WHERE payment_id = ? "
                            + "AND entry_type = 'DEBIT'", Integer.class, heldPayment);
            Integer feeRows = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ledger_entries WHERE payment_id = ? "
                            + "AND entry_type = 'FEE_INCOME'", Integer.class, heldPayment);
            Integer auditRows = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM audit_logs WHERE actor_account_id = ? "
                            + "AND ledger_entry_id IN (SELECT id FROM ledger_entries "
                            + "WHERE payment_id = ?)", Integer.class, owner.getId(), heldPayment);
            assertThat(debitRows).isEqualTo(1);
            assertThat(feeRows).isEqualTo(1);
            assertThat(auditRows).isEqualTo(3);
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean placeHold(UUID accountId, UUID paymentId,
            CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        start.await();
        return walletPort.placeHold(accountId, paymentId, Money.of("80.00"));
    }

    private UUID insertInitiatedPayment(UUID accountId, String amount, String fee) {
        UUID paymentId = UUID.randomUUID();
        UUID walletId = persistence.findWalletByAccountId(accountId).orElseThrow().id();
        jdbc.update("INSERT INTO payments (id, reference, customer_account_id, wallet_id, "
                        + "biller_service_id, biller_account_ref, idempotency_key, amount, "
                        + "fee_amount, total_amount, status) VALUES (?, ?, ?, ?, "
                        + "(SELECT id FROM biller_services WHERE code = 'ELECTRICITY'), "
                        + "?, ?, ?, ?, ?, 'INITIATED')",
                paymentId, "CONCURRENCY-" + paymentId, accountId, walletId,
                "meter-" + paymentId, "idem-" + paymentId,
                new BigDecimal(amount), new BigDecimal(fee),
                new BigDecimal(amount).add(new BigDecimal(fee)));
        return paymentId;
    }
}
