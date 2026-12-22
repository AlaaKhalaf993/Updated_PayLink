package com.paylink.notifications;
import static org.assertj.core.api.Assertions.assertThat;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class NotificationDispatcherTest {

private Notification newSms() {
return new Notification(NotificationChannel.SMS, "+20 100 000 0000", "Payment completed");
}

@Test
void marksNotificationUndeliveredAfterThreeRetriesWhenProviderIsDown() {
NotificationDispatcher dispatcher = new NotificationDispatcher(notification -> {
throw new NotificationSendException("SMS provider is down");
}, Duration.ZERO);

Notification notification = newSms();
dispatcher.deliver(notification);

assertThat(notification.status()).isEqualTo(NotificationStatus.UNDELIVERED);
assertThat(notification.attempts()).isEqualTo(4);
assertThat(notification.retryCount()).isEqualTo(3);
assertThat(notification.failureReason()).isEqualTo("SMS provider is down");
}

@Test
void marksNotificationSentOnFirstAttemptWhenProviderWorks() {
NotificationDispatcher dispatcher = new NotificationDispatcher(notification -> { }, Duration.ZERO);

Notification notification = newSms();
dispatcher.deliver(notification);

assertThat(notification.status()).isEqualTo(NotificationStatus.SENT);
assertThat(notification.attempts()).isEqualTo(1);
assertThat(notification.retryCount()).isZero();
assertThat(notification.failureReason()).isNull();
}

@Test
void catchesAnyRuntimeExceptionFromTheProvider() {
NotificationDispatcher dispatcher = new NotificationDispatcher(notification -> {
throw new IllegalStateException("provider blew up");
}, Duration.ZERO);

Notification notification = newSms();
dispatcher.deliver(notification);

assertThat(notification.status()).isEqualTo(NotificationStatus.UNDELIVERED);
assertThat(notification.failureReason()).isEqualTo("provider blew up");
}
}