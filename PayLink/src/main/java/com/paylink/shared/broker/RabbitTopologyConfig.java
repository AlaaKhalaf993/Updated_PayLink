package com.paylink.shared.broker;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Declares the broker topology from architecture.md section 8.1: two durable topic exchanges, one
 * queue per consumer, and a dead-letter exchange so a message a consumer keeps failing on is parked
 * instead of retried forever.
 *
 * <p>Disabled unless {@code paylink.broker.enabled=true}, so the in-process transport stays the
 * default and the test suite never needs a running RabbitMQ (ADR-02).
 */
@Configuration
@ConditionalOnProperty(name = "paylink.broker.enabled", havingValue = "true")
public class RabbitTopologyConfig {

    public static final String PAYMENTS_EXCHANGE = "paylink.payments";
    public static final String PAYMENTS_ROUTING_KEY = "payment.status.changed";
    public static final String NOTIFICATIONS_QUEUE = "paylink.notifications.payment-events";
    public static final String FEES_QUEUE = "paylink.fees.payment-events";

    public static final String SETTLEMENTS_EXCHANGE = "paylink.settlements";
    public static final String SETTLEMENTS_ROUTING_KEY = "settlement.file.received";
    public static final String RECONCILIATION_QUEUE = "paylink.reconciliation.settlement-files";

    public static final String DEAD_LETTER_EXCHANGE = "paylink.dlx";
    public static final String NOTIFICATIONS_DLQ = NOTIFICATIONS_QUEUE + ".dlq";
    public static final String FEES_DLQ = FEES_QUEUE + ".dlq";
    public static final String RECONCILIATION_DLQ = RECONCILIATION_QUEUE + ".dlq";

    @Bean
    TopicExchange paymentsExchange() {
        return new TopicExchange(PAYMENTS_EXCHANGE, true, false);
    }

    @Bean
    TopicExchange settlementsExchange() {
        return new TopicExchange(SETTLEMENTS_EXCHANGE, true, false);
    }

    @Bean
    TopicExchange deadLetterExchange() {
        return new TopicExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue notificationsQueue() {
        return QueueBuilder.durable(NOTIFICATIONS_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(NOTIFICATIONS_DLQ)
                .build();
    }

    @Bean
    Queue feesQueue() {
        return QueueBuilder.durable(FEES_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(FEES_DLQ)
                .build();
    }

    @Bean
    Queue reconciliationQueue() {
        return QueueBuilder.durable(RECONCILIATION_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(RECONCILIATION_DLQ)
                .build();
    }

    @Bean
    Queue notificationsDeadLetterQueue() {
        return QueueBuilder.durable(NOTIFICATIONS_DLQ).build();
    }

    @Bean
    Queue feesDeadLetterQueue() {
        return QueueBuilder.durable(FEES_DLQ).build();
    }

    @Bean
    Queue reconciliationDeadLetterQueue() {
        return QueueBuilder.durable(RECONCILIATION_DLQ).build();
    }

    @Bean
    Binding notificationsBinding(Queue notificationsQueue, TopicExchange paymentsExchange) {
        return BindingBuilder.bind(notificationsQueue)
                .to(paymentsExchange)
                .with(PAYMENTS_ROUTING_KEY);
    }

    @Bean
    Binding feesBinding(Queue feesQueue, TopicExchange paymentsExchange) {
        return BindingBuilder.bind(feesQueue)
                .to(paymentsExchange)
                .with(PAYMENTS_ROUTING_KEY);
    }

    @Bean
    Binding reconciliationBinding(Queue reconciliationQueue, TopicExchange settlementsExchange) {
        return BindingBuilder.bind(reconciliationQueue)
                .to(settlementsExchange)
                .with(SETTLEMENTS_ROUTING_KEY);
    }

    @Bean
    Binding notificationsDeadLetterBinding(
            Queue notificationsDeadLetterQueue, TopicExchange deadLetterExchange) {
        return BindingBuilder.bind(notificationsDeadLetterQueue)
                .to(deadLetterExchange)
                .with(NOTIFICATIONS_DLQ);
    }

    @Bean
    Binding feesDeadLetterBinding(Queue feesDeadLetterQueue, TopicExchange deadLetterExchange) {
        return BindingBuilder.bind(feesDeadLetterQueue)
                .to(deadLetterExchange)
                .with(FEES_DLQ);
    }

    @Bean
    Binding reconciliationDeadLetterBinding(
            Queue reconciliationDeadLetterQueue, TopicExchange deadLetterExchange) {
        return BindingBuilder.bind(reconciliationDeadLetterQueue)
                .to(deadLetterExchange)
                .with(RECONCILIATION_DLQ);
    }

       
        @Bean
    MessageConverter jsonMessageConverter() {
    ObjectMapper mapper = new ObjectMapper();
    mapper.registerModule(new JavaTimeModule());
    mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    return new Jackson2JsonMessageConverter(mapper);
    }
}