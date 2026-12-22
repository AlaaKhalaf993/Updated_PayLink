package com.paylink.payments;

import com.paylink.billers.BillerAdapters;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "paylink.payments.enabled", havingValue = "true")
public class PaymentConfig {

@Bean
public JdbcPaymentRepository paymentRepository(JdbcTemplate jdbc) {
return new JdbcPaymentRepository(jdbc);
}

@Bean
public IdempotencyService idempotencyService(JdbcTemplate jdbc, Clock clock) {
return new IdempotencyService(new JdbcIdempotencyStore(jdbc), clock, Duration.ofHours(24));
}

@Bean
@Primary
public PaymentService paymentService(IdempotencyService idempotency,
JdbcPaymentRepository repository,
ServiceRulesPort rules,
FeePort fees,
FraudPort fraud,
AgentValidationPort agents,
WalletPort wallet,
BillerAdapters billers,
PaymentEventPublisher events,
Clock clock) {
return new PaymentService(idempotency, repository, rules, fees, fraud, agents, wallet, billers,
events, clock);
}
}