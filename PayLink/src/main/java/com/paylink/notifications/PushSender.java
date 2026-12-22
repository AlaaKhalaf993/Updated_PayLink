package com.paylink.notifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mock push provider. */
public class PushSender implements NotificationSender {

private static final Logger log = LoggerFactory.getLogger(PushSender.class);

@Override
public void send(Notification notification) {
log.info("PUSH to {}: {}", notification.recipient(), notification.message());
}
}