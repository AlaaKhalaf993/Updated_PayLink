package com.paylink.payments;

import com.paylink.shared.PaymentEvent;
import com.paylink.shared.broker.RabbitTopologyConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Broker transport: the event goes to the payments exchange, and each consumer queue gets its own
 * copy (ADR-02, ADR-06). Chosen only when paylink.broker.enabled=true.
 */
@Component
@ConditionalOnProperty(name = "paylink.broker.enabled", havingValue = "true")
public class RabbitPaymentEventPublisher implements PaymentEventPublisher {

    private final RabbitTemplate rabbit;

    public RabbitPaymentEventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    @Override
    public void publish(PaymentEvent event) {
        rabbit.convertAndSend(RabbitTopologyConfig.PAYMENTS_EXCHANGE,
                RabbitTopologyConfig.PAYMENTS_ROUTING_KEY, event);
    }
}
