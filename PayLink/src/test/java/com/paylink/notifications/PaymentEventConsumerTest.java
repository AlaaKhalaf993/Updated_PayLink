package com.paylink.notifications;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.shared.Money;
import com.paylink.shared.PaymentEvent;
import com.paylink.shared.Reference;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentEventConsumerTest {

private final NotificationObserver observer = mock(NotificationObserver.class);
private final NotificationRepository repository = mock(NotificationRepository.class);
private final PaymentEventConsumer consumer = new PaymentEventConsumer(observer, repository);

private static PaymentEvent event() {
return new PaymentEvent(UUID.randomUUID(), UUID.randomUUID(),
new Reference("REF-2026-0001"), Money.of("250.00"), "COMPLETED", null, null);
}

@Test
void handsANewEventToTheObserver() {
PaymentEvent event = event();
when(repository.existsByEventId(event.eventId())).thenReturn(false);

consumer.onPaymentEvent(event);

verify(observer).onPaymentEvent(event);
}

@Test
void dropsARedeliveredEvent() {
PaymentEvent event = event();
when(repository.existsByEventId(event.eventId())).thenReturn(true);

consumer.onPaymentEvent(event);

verify(observer, never()).onPaymentEvent(any());
}
}