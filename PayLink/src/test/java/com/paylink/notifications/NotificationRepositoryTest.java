package com.paylink.notifications;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.shared.Money;
import com.paylink.shared.PaymentEvent;
import com.paylink.shared.Reference;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class NotificationRepositoryTest {

    @Autowired
    private NotificationRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    private UUID accountId;
    private UUID paymentId;
    private String reference;

    @BeforeEach
    void seedAnAccountAndAPayment() {
        accountId = UUID.randomUUID();
        paymentId = UUID.randomUUID();
        reference = "REF-" + paymentId;

        jdbc.update("INSERT INTO accounts (id, full_name, mobile_number, email, password_hash, role, "
                        + "verification_level) VALUES (?, ?, ?, ?, ?, 'CUSTOMER', 'BASIC')",
                accountId, "Mariam Test", "+20" + accountId.toString().substring(0, 9),
                "test-" + accountId + "@example.com", "hash");

        UUID walletId = UUID.randomUUID();
        jdbc.update("INSERT INTO wallets (id, account_id, wallet_type) VALUES (?, ?, 'CUSTOMER')",
                walletId, accountId);

        UUID serviceId = jdbc.queryForObject("SELECT id FROM biller_services LIMIT 1", UUID.class);

        jdbc.update("INSERT INTO payments (id, reference, customer_account_id, wallet_id, biller_service_id, "
                        + "biller_account_ref, idempotency_key, amount, fee_amount, total_amount, status) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED')",
                paymentId, reference, accountId, walletId, serviceId, "BILLER-ACC-1", "idem-" + paymentId,
                new BigDecimal("250.00"), new BigDecimal("0.00"), new BigDecimal("250.00"));
    }

    @Test
    void savesTheNotificationWithItsRetryCountAndFailureReason() {
        PaymentEvent event = new PaymentEvent(paymentId, accountId, new Reference(reference),
                Money.of("250.00"), "FAILED", "Biller refused the payment", null);

        Notification notification = Notification.forPayment(event, NotificationChannel.SMS,
                "+20 100 000 0000", "Payment 250.00 EGP for " + reference + " failed");

        notification.recordAttempt();
        notification.recordAttempt();
        notification.markUndelivered("SMS provider is down");

        Notification saved = repository.save(notification);
        Notification reloaded = repository.findById(saved.id()).orElseThrow();

        assertThat(reloaded.retryCount()).isEqualTo(1);
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(reloaded.failureReason()).isEqualTo("SMS provider is down");
        assertThat(reloaded.paymentId()).isEqualTo(paymentId);
        assertThat(reloaded.accountId()).isEqualTo(accountId);
        assertThat(repository.findByPaymentId(paymentId)).hasSize(1);
    }
}