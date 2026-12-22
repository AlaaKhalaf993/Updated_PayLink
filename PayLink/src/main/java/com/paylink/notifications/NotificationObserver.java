package com.paylink.notifications;

import com.paylink.shared.AccountContacts;
import com.paylink.shared.PaymentEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Observer: reacts to PaymentEvent, creates the notification row and sends it.
 * Never throws: a notification failure must never affect the payment (FR-22).
 */
@Component
public class NotificationObserver {

    private static final Logger log = LoggerFactory.getLogger(NotificationObserver.class);

    private final NotificationStore store;
    private final NotificationSenders senders;
    private final NotificationTemplates templates;
    private final AccountContacts contacts;

    public NotificationObserver(NotificationStore store, NotificationSenders senders,
                                NotificationTemplates templates, AccountContacts contacts) {
        this.store = store;
        this.senders = senders;
        this.templates = templates;
        this.contacts = contacts;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPaymentEvent(PaymentEvent event) {
        if (!"COMPLETED".equals(event.newStatus()) && !event.isFailure()) {
            return;
        }
        try {
            NotificationChannel channel = NotificationChannel.SMS;
            Notification notification = Notification.forPayment(event, channel,
                    contacts.mobileNumber(event.accountId()).orElse(null),
                    templates.messageFor(event));

            Notification saved = store.savePending(notification);
            new NotificationDispatcher(senders.forChannel(channel)).deliver(saved);
            store.saveResult(saved);
        } catch (RuntimeException e) {
            log.warn("Notification for payment {} could not be sent: {}", event.paymentId(),
                    e.toString());
        }
    }
}
