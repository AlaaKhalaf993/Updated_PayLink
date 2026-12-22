package com.paylink.fraud;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.application.AccountApplicationService;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.VerificationLevel;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Integration coverage for the persisted single, daily and velocity fraud
 * limits.
 */
@SpringBootTest(properties = "paylink.payments.enabled=false")
class FraudRulesIntegrationTest {
        @Autowired
        private AccountApplicationService accounts;
        @Autowired
        private SinglePaymentLimitRule singlePayment;
        @Autowired
        private DailyPaymentLimitRule dailyPayment;
        @Autowired
        private VelocityRule velocity;
        @Autowired
        private BlockedAccountRule blockedAccount;
        @Autowired
        private JdbcTemplate jdbc;
        @Autowired
        private AccountRepositoryPort accountRepository;
        @Autowired
        private Clock clock;

        @Test
        void enforcesMinimumAndMaximumSinglePayment() {
                UUID accountId = customer().getId();

                assertThat(singlePayment.check(accountId, Money.of("4.99")))
                                .contains("Minimum payment is 5.00 EGP");
                assertThat(singlePayment.check(accountId, Money.of("10000.01")))
                                .contains("Maximum single payment is 10000.00 EGP");
                assertThat(singlePayment.check(accountId, Money.of("10000.00"))).isEmpty();
        }

        @Test
        void appliesTheBasicDailyLimitToExistingSuccessfulPayments() {
                UUID accountId = customer().getId();
                insertPayment(accountId, new BigDecimal("4999.00"), "COMPLETED");
                insertPayment(accountId, new BigDecimal("1.00"), "INITIATED");

                assertThat(dailyPayment.check(accountId, Money.of("1.00"))).isEmpty();

                insertPayment(accountId, new BigDecimal("1.00"), "INITIATED");

                assertThat(dailyPayment.check(accountId, Money.of("1.00")))
                                .contains("Daily basic limit of 5000.00 EGP exceeded");
        }

        @Test
        void appliesTheVerifiedDailyLimitAtItsExactBoundary() {
                UUID accountId = customer().getId();
                String unique = UUID.randomUUID().toString();
                Account admin = accountRepository.save(new Account("Fraud Admin", "+204"
                        + unique.replace("-", "").substring(0, 9), "fraud-admin-" + unique
                        + "@paylink.test", "hash", Role.ADMIN));
                accounts.upgradeVerification(accountId, VerificationLevel.VERIFIED, admin.getId());
                insertPayment(accountId, new BigDecimal("29999.00"), "COMPLETED");

                assertThat(dailyPayment.check(accountId, Money.of("1.00"))).isEmpty();

                insertPayment(accountId, new BigDecimal("1.00"), "COMPLETED");
                assertThat(jdbc.queryForObject("SELECT verification_level FROM accounts WHERE id = ?",
                        String.class, accountId)).isEqualTo("VERIFIED");
                assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM payments "
                                + "WHERE customer_account_id = ? AND status = 'COMPLETED'",
                        BigDecimal.class, accountId)).isEqualByComparingTo("30000.00");
                assertThat(dailyPayment.check(accountId, Money.of("0.01"))).isEmpty();
                insertPayment(accountId, new BigDecimal("0.01"), "INITIATED");
                assertThat(dailyPayment.check(accountId, Money.of("0.01")))
                                .contains("Daily verified limit of 30000.00 EGP exceeded");
        }

        @Test
        void blocksAfterMoreThanFivePaymentsWithinSixtySecondsForTenMinutes() {
                UUID accountId = customer().getId();
                for (int index = 0; index < 6; index++) {
                        insertPayment(accountId, new BigDecimal("10.00"), "INITIATED");
                }

                assertThat(velocity.check(accountId, Money.of("10.00")))
                                .hasValueSatisfying(reason -> assertThat(reason)
                                                .startsWith("More than 5 payments within 60 seconds")
                                                .contains("blocked for 10 minutes"));
                assertThat(blockedAccount.check(accountId, Money.of("10.00")))
                                .contains("Account is blocked");
                Integer remainingMinutes = jdbc.queryForObject(
                                "SELECT DATEDIFF('MINUTE', ?, blocked_until) "
                                                + "FROM accounts WHERE id = ?",
                                Integer.class, java.time.LocalDateTime.now(clock), accountId);
                assertThat(remainingMinutes).isBetween(9, 10);
        }

        @Test
        void anExpiredTimedBlockNoLongerBlocksButAnIndefiniteBlockStillDoes() {
                UUID accountId = customer().getId();
                jdbc.update("UPDATE accounts SET is_blocked = TRUE, blocked_until = ? WHERE id = ?",
                        LocalDateTime.now(clock).minusSeconds(1), accountId);
                assertThat(blockedAccount.check(accountId, Money.of("10.00"))).isEmpty();

                jdbc.update("UPDATE accounts SET blocked_until = NULL WHERE id = ?", accountId);
                assertThat(blockedAccount.check(accountId, Money.of("10.00")))
                        .contains("Account is blocked");
        }

        private Account customer() {
                String unique = UUID.randomUUID().toString();
                return accounts.register("Fraud Test", "+207" + unique.replace("-", "").substring(0, 9),
                                "fraud-" + unique + "@paylink.test", "password123".toCharArray(),
                                Role.CUSTOMER, null);
        }

        private void insertPayment(UUID accountId, BigDecimal amount, String status) {
                UUID paymentId = UUID.randomUUID();
                UUID walletId = jdbc.queryForObject("SELECT id FROM wallets WHERE account_id = ?",
                                UUID.class, accountId);
                jdbc.update("INSERT INTO payments (id, reference, customer_account_id, wallet_id, "
                                + "biller_service_id, biller_account_ref, idempotency_key, amount, "
                                + "fee_amount, total_amount, status) VALUES (?, ?, ?, ?, "
                                + "(SELECT id FROM biller_services WHERE code = 'ELECTRICITY'), "
                                + "?, ?, ?, 0.00, ?, ?)",
                                paymentId, "FRAUD-" + paymentId, accountId, walletId,
                                "meter-" + paymentId, "fraud-idem-" + paymentId, amount, amount, status);
        }
}
