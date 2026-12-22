package com.paylink.payments;

import com.paylink.shared.PaymentEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Default transport: the event travels as a Spring application event, so the observers run in the
 * same JVM right after the payment transaction commits (ADR-02).
 */
@Component
@ConditionalOnProperty(name = "paylink.broker.enabled", havingValue = "false",
        matchIfMissing = true)
public class InProcessPaymentEventPublisher implements PaymentEventPublisher {

    private final ApplicationEventPublisher events;

    public InProcessPaymentEventPublisher(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    public void publish(PaymentEvent event) {
        events.publishEvent(event);
    }
}
