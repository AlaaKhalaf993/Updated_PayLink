package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.application.AccountApplicationService;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.shared.Money;
import com.paylink.shared.PaymentEvent;
import com.paylink.shared.Reference;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = "paylink.payments.enabled=false")
class AgentCommissionEventListenerTest {
    @Autowired
    private AccountApplicationService accounts;
    @Autowired
    private AccountRepositoryPort accountRepository;
    @Autowired
    private AgentCommissionEventListener listener;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void creditsFortyPercentOfTheFeeOnceAfterCompletion() {
        Account admin = accountRepository.save(new Account("Test Admin", "+20111111111",
                "admin-" + UUID.randomUUID() + "@paylink.test", "not-used", Role.ADMIN));
        String unique = UUID.randomUUID().toString();
        Account agent = accounts.register("Test Agent", "+20" + unique.substring(0, 10),
                "agent-" + unique + "@paylink.test", "password123".toCharArray(),
                Role.AGENT, admin.getId());
        Account customer = accounts.register("Test Customer", "+21" + unique.substring(0, 10),
                "customer-" + unique + "@paylink.test", "password123".toCharArray(),
                Role.CUSTOMER, null);
        UUID paymentId = UUID.randomUUID();
        UUID walletId = jdbc.queryForObject("SELECT id FROM wallets WHERE account_id = ?",
                UUID.class, customer.getId());
        jdbc.update("INSERT INTO payments (id, reference, customer_account_id, agent_account_id, "
                        + "wallet_id, biller_service_id, biller_account_ref, idempotency_key, "
                        + "amount, fee_amount, total_amount, status) VALUES (?, ?, ?, ?, ?, "
                        + "(SELECT id FROM biller_services WHERE code = 'ELECTRICITY'), ?, ?, "
                        + "78.00, 2.00, 80.00, 'COMPLETED')",
                paymentId, "AGENT-COMMISSION-" + paymentId, customer.getId(), agent.getId(),
                walletId, "meter-" + paymentId, "idem-" + paymentId);
        PaymentEvent event = new PaymentEvent(paymentId, customer.getId(),
                new Reference("commission-" + paymentId), Money.of("78.00"), "COMPLETED",
                null, java.time.Instant.now());

        PaymentEvent failedEvent = new PaymentEvent(paymentId, customer.getId(),
                new Reference("failed-commission-" + paymentId), Money.of("78.00"), "FAILED",
                "Biller refused", java.time.Instant.now());
        listener.onPaymentEvent(failedEvent);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM commissions WHERE payment_id = ?",
                Integer.class, paymentId)).isZero();

        listener.onPaymentEvent(event);
        listener.onPaymentEvent(event);

        BigDecimal commission = jdbc.queryForObject(
                "SELECT amount FROM commissions WHERE payment_id = ?", BigDecimal.class, paymentId);
        BigDecimal agentBalance = jdbc.queryForObject(
                "SELECT COALESCE(SUM(le.available_delta), 0) FROM ledger_entries le "
                        + "JOIN wallets w ON w.id = le.wallet_id WHERE w.account_id = ?",
                BigDecimal.class, agent.getId());
        Integer commissionCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM commissions WHERE payment_id = ?", Integer.class, paymentId);

        assertThat(commission).isEqualByComparingTo("0.80");
        assertThat(agentBalance).isEqualByComparingTo("0.80");
        assertThat(commissionCount).isEqualTo(1);
    }
}
