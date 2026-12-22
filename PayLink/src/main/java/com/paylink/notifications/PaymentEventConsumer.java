package com.paylink.notifications;

import com.paylink.shared.PaymentEvent;
import com.paylink.shared.broker.RabbitTopologyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
* Broker adapter for notifications: takes a PaymentEvent off the queue and hands it to the same
* observer the in-process transport uses, so the notification rules live in one place.
*
* <p>Broker delivery is at-least-once (ADR-06), so a redelivered event is dropped by its eventId
* instead of sending the customer a second SMS.
*/
@Component
@ConditionalOnProperty(name = "paylink.broker.enabled", havingValue = "true")
public class PaymentEventConsumer {

private static final Logger log = LoggerFactory.getLogger(PaymentEventConsumer.class);

private final NotificationObserver observer;
private final NotificationRepository repository;

public PaymentEventConsumer(NotificationObserver observer, NotificationRepository repository) {
this.observer = observer;
this.repository = repository;
}

@RabbitListener(queues = RabbitTopologyConfig.NOTIFICATIONS_QUEUE)
public void onPaymentEvent(PaymentEvent event) {
if (repository.existsByEventId(event.eventId())) {
log.info("Payment event {} was already handled, redelivery dropped", event.eventId());
return;
}
observer.onPaymentEvent(event);
}
}