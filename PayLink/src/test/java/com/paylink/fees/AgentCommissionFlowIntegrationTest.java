package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.paylink.accounts.application.AccountApplicationService;
import com.paylink.accounts.application.WalletApplicationService;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.FundingSource;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerAdapters;
import com.paylink.billers.BillerOutcome;
import com.paylink.payments.AgentValidationPort;
import com.paylink.payments.FeePort;
import com.paylink.payments.FraudPort;
import com.paylink.payments.IdempotencyRecord;
import com.paylink.payments.IdempotencyService;
import com.paylink.payments.IdempotencyStore;
import com.paylink.payments.JdbcPaymentRepository;
import com.paylink.payments.PayCommand;
import com.paylink.payments.Payment;
import com.paylink.payments.PaymentService;
import com.paylink.payments.ServiceRulesPort;
import com.paylink.payments.WalletPort;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = "paylink.payments.enabled=true")
class AgentCommissionFlowIntegrationTest {

    @Autowired
    private AccountApplicationService accounts;
    @Autowired
    private AccountRepositoryPort accountRepository;
    @Autowired
    private WalletApplicationService wallets;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private FeePort fees;
    @Autowired
    private FraudPort fraud;
    @Autowired
    private AgentValidationPort agentValidation;
    @Autowired
    private WalletPort wallet;
    @Autowired
    private Clock clock;
    @Autowired
    private org.springframework.context.ApplicationEventPublisher events;
    private PaymentService payments;
    private JdbcPaymentRepository paymentRepository;
    @Autowired
    private ServiceRulesPort serviceRules;
    @MockitoBean
    private BillerAdapters billers;
    private final BillerAdapter electroCo = mock(BillerAdapter.class);

    @BeforeEach
    void setUpPaymentServiceWithRealPersistenceAndEvents() {
        paymentRepository = new JdbcPaymentRepository(jdbc);
        payments = new PaymentService(new IdempotencyService(new InMemoryIdempotencyStore(),
                clock, Duration.ofHours(24)), paymentRepository, serviceRules, fees, fraud,
                agentValidation, wallet, billers, events::publishEvent, clock);
    }

    @Test
    void realAgentPaymentPersistsAttributionAndCreditsCommissionOnlyOnCompletion() {
        when(billers.forBiller(new BillerId("ELECTROCO"))).thenReturn(electroCo);
        when(electroCo.pay(any())).thenReturn(
                BillerOutcome.CONFIRMED, BillerOutcome.REFUSED, BillerOutcome.UNKNOWN);

        String unique = UUID.randomUUID().toString();
        Account admin = accountRepository.save(new Account("Commission Admin", "+100" + suffix(unique),
                "commission-admin-" + unique + "@test.local", "hash", Role.ADMIN));
        Account agent = accounts.register("Commission Agent", "+101" + suffix(unique),
                "commission-agent-" + unique + "@test.local", "password123".toCharArray(),
                Role.AGENT, admin.getId());
        Account customer = accounts.register("Commission Customer", "+102" + suffix(unique),
                "commission-customer-" + unique + "@test.local", "password123".toCharArray(),
                Role.CUSTOMER, null);
        wallets.topUp(customer.getId(), FundingSource.SIMULATED_CARD,
                new BigDecimal("100.00"), customer.getId());

        Payment completed = payments.pay(command(customer.getId(), agent.getId(), "commission-ok"));
        Payment retried = payments.pay(command(customer.getId(), agent.getId(), "commission-ok"));
        Payment reloaded = paymentRepository.findById(completed.id()).orElseThrow();
        assertThat(completed.status()).isEqualTo(com.paylink.payments.PaymentStatus.COMPLETED);
        assertThat(retried.id()).isEqualTo(completed.id());
        assertThat(reloaded.agentAccountId()).isEqualTo(agent.getId());
        assertThat(commissionCount(completed.id())).isEqualTo(1);
        assertThat(commissionAmount(completed.id())).isEqualByComparingTo("1.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE actor_account_id = ? "
                + "AND action = 'AGENT_COMMISSION_CREDITED'", Integer.class, agent.getId()))
                .isEqualTo(1);

        Payment refused = payments.pay(command(customer.getId(), agent.getId(), "commission-refused"));
        Payment unknown = payments.pay(command(customer.getId(), agent.getId(), "commission-unknown"));
        assertThat(refused.status()).isEqualTo(com.paylink.payments.PaymentStatus.REFUNDED);
        assertThat(unknown.status()).isEqualTo(com.paylink.payments.PaymentStatus.UNKNOWN);
        assertThat(commissionCount(refused.id())).isZero();
        assertThat(commissionCount(unknown.id())).isZero();
    }

    @Test
    void rejectsCustomerAccountUsedAsAgentAttribution() {
        String unique = UUID.randomUUID().toString();
        Account customer = accounts.register("Not Agent", "+103" + suffix(unique),
                "not-agent-" + unique + "@test.local", "password123".toCharArray(),
                Role.CUSTOMER, null);

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                payments.pay(command(customer.getId(), customer.getId(), "invalid-agent")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not an agent");
    }

    @Test
    void simultaneousPaymentsCannotBothPassTheBasicDailyLimit() throws Exception {
        when(billers.forBiller(new BillerId("ELECTROCO"))).thenReturn(electroCo);
        when(electroCo.pay(any())).thenReturn(BillerOutcome.PENDING);
        String unique = UUID.randomUUID().toString();
        Account customer = accounts.register("Concurrent Customer", "+104" + suffix(unique),
                "concurrent-customer-" + unique + "@test.local", "password123".toCharArray(),
                Role.CUSTOMER, null);
        wallets.topUp(customer.getId(), FundingSource.SIMULATED_CARD,
                new BigDecimal("10000.00"), customer.getId());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Payment> first = executor.submit(() -> concurrentPay(customer.getId(),
                    "daily-race-1", ready, start));
            Future<Payment> second = executor.submit(() -> concurrentPay(customer.getId(),
                    "daily-race-2", ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Payment> results = List.of(first.get(10, TimeUnit.SECONDS),
                    second.get(10, TimeUnit.SECONDS));

            assertThat(results.stream().filter(payment ->
                    payment.status() != com.paylink.payments.PaymentStatus.REJECTED).count())
                    .isLessThanOrEqualTo(1);
            assertThat(wallets.balances(customer.getId()).available().amount()).isNotNegative();
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private Payment concurrentPay(UUID customerId, String key, CountDownLatch ready,
                                  CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent payment start was not released");
        }
        return payments.pay(new PayCommand(customerId, new BillerId("ELECTROCO"),
                new ServiceId("ELECTRICITY"), "meter-race", Money.of("3000.00"), key));
    }

    private static PayCommand command(UUID customerId, UUID agentId, String key) {
        return new PayCommand(customerId, new BillerId("ELECTROCO"),
                new ServiceId("ELECTRICITY"), "meter-12345678", Money.of("10.00"), key,
                agentId);
    }

    private int commissionCount(UUID paymentId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM commissions WHERE payment_id = ?",
                Integer.class, paymentId);
    }

    private BigDecimal commissionAmount(UUID paymentId) {
        return jdbc.queryForObject("SELECT amount FROM commissions WHERE payment_id = ?",
                BigDecimal.class, paymentId);
    }

    private static String suffix(String value) {
        return value.replace("-", "").substring(0, 10);
    }

    private static final class InMemoryIdempotencyStore implements IdempotencyStore {
        private final Map<String, IdempotencyRecord> records = new ConcurrentHashMap<>();

        private static String key(UUID accountId, String key) {
            return accountId + "|" + key;
        }

        @Override
        public Optional<IdempotencyRecord> find(UUID accountId, String key) {
            return Optional.ofNullable(records.get(key(accountId, key)));
        }

        @Override
        public synchronized boolean reserve(IdempotencyRecord record, Instant now) {
            String key = key(record.accountId(), record.key());
            IdempotencyRecord existing = records.get(key);
            if (existing != null && existing.expiresAt().isAfter(now)) {
                return false;
            }
            records.put(key, record);
            return true;
        }

        @Override
        public void complete(UUID accountId, String key, String response) {
            records.computeIfPresent(key(accountId, key),
                    (ignored, record) -> record.withResponse(response));
        }

        @Override
        public void release(UUID accountId, String key) {
            records.remove(key(accountId, key));
        }
    }
}
