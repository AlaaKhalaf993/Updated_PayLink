package com.paylink.notifications;

import com.paylink.shared.PaymentEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "payment_id")
    private UUID paymentId;

    /** The PaymentEvent that produced this row, so a redelivery from the broker is dropped. */
    @Column(name = "event_id")
    private UUID eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 10)
    private NotificationChannel channel;

    @Column(name = "recipient", length = 255)
    private String recipient;

    @Column(name = "message", nullable = false, length = 1000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private NotificationStatus status = NotificationStatus.PENDING;

    /** Retries already done after the first attempt: 0..3 (notifications.retry_count). */
    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    /** Sends so far in this run. Not a column. */
    @Transient
    private int attempts;

    protected Notification() {
        // for JPA
    }

    public Notification(NotificationChannel channel, String recipient, String message) {
        this(UUID.randomUUID(), null, null, null, channel, recipient, message);
    }

    private Notification(UUID id, UUID accountId, UUID paymentId, UUID eventId,
                         NotificationChannel channel, String recipient, String message) {
        this.id = id;
        this.accountId = accountId;
        this.paymentId = paymentId;
        this.eventId = eventId;
        this.channel = channel;
        this.recipient = recipient;
        this.message = message;
    }

    public static Notification forPayment(PaymentEvent event, NotificationChannel channel,
                                          String recipient, String message) {
        return new Notification(UUID.randomUUID(), event.accountId(), event.paymentId(),
                event.eventId(), channel, recipient, message);
    }

    public UUID id() {
        return id;
    }

    public UUID accountId() {
        return accountId;
    }

    public UUID paymentId() {
        return paymentId;
    }

    public UUID eventId() {
        return eventId;
    }

    public NotificationChannel channel() {
        return channel;
    }

    public String recipient() {
        return recipient;
    }

    public String message() {
        return message;
    }

    public NotificationStatus status() {
        return status;
    }

    public int retryCount() {
        return retryCount;
    }

    public int attempts() {
        return attempts;
    }

    public Instant lastAttemptAt() {
        return lastAttemptAt;
    }

    public String failureReason() {
        return failureReason;
    }

    public void recordAttempt() {
        if (attempts > 0) {
            retryCount = Math.min(retryCount + 1, 3);
        }
        attempts++;
        lastAttemptAt = Instant.now();
    }

    public void markSent() {
        status = NotificationStatus.SENT;
        failureReason = null;
    }

    public void markUndelivered() {
        markUndelivered(null);
    }

    public void markUndelivered(String reason) {
        status = NotificationStatus.UNDELIVERED;
        failureReason = reason;
    }
}