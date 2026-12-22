package com.paylink.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.shared.AccountContacts;
import com.paylink.shared.Money;
import com.paylink.shared.PaymentEvent;
import com.paylink.shared.Reference;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotificationObserverTest {

    private final NotificationStore store = mock(NotificationStore.class);
    private final NotificationSenders senders = mock(NotificationSenders.class);
    private final AccountContacts contacts = new AccountContacts() {
        @Override
        public Optional<String> mobileNumber(UUID accountId) {
            return Optional.of("+20 100 000 0000");
        }

        @Override
        public Optional<String> email(UUID accountId) {
            return Optional.of("customer@example.com");
        }
    };
    private final NotificationObserver observer =
            new NotificationObserver(store, senders, new NotificationTemplates(), contacts);

    @Test
    void neverThrowsWhenTheProviderIsDown() {
        when(store.savePending(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(senders.forChannel(NotificationChannel.SMS))
                .thenReturn(notification -> {
                    throw new NotificationSendException("SMS provider is down");
                });

        PaymentEvent event = new PaymentEvent(UUID.randomUUID(), UUID.randomUUID(),
                new Reference("REF-2026-0001"), Money.of("250.00"), "COMPLETED", null, null);

        assertThatCode(() -> observer.onPaymentEvent(event)).doesNotThrowAnyException();

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(store).saveResult(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(captor.getValue().retryCount()).isEqualTo(3);
        assertThat(captor.getValue().failureReason()).isEqualTo("SMS provider is down");
    }
}
