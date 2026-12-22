package com.paylink.notifications;

import java.time.Duration;

/**
* Sends one notification, retrying up to 3 times, and never throws:
* a notification failure must never affect the payment (FR-22, glossary).
*/
public class NotificationDispatcher {

private static final int MAX_RETRIES = 3;
private static final Duration DEFAULT_BACKOFF = Duration.ofMillis(200);

private final NotificationSender sender;
private final Duration backoff;

public NotificationDispatcher(NotificationSender sender) {
this(sender, DEFAULT_BACKOFF);
}

public NotificationDispatcher(NotificationSender sender, Duration backoff) {
this.sender = sender;
this.backoff = backoff;
}

public void deliver(Notification notification) {
String lastError = null;
for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
notification.recordAttempt();
try {
sender.send(notification);
notification.markSent();
return;
} catch (RuntimeException e) {
lastError = describe(e);
if (attempt < MAX_RETRIES) {
pause();
}
}
}
notification.markUndelivered(lastError);
}

private void pause() {
if (backoff.isZero() || backoff.isNegative()) {
return;
}
try {
Thread.sleep(backoff.toMillis());
} catch (InterruptedException e) {
Thread.currentThread().interrupt();
}
}

private String describe(RuntimeException e) {
String message = e.getMessage();
return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
}
}