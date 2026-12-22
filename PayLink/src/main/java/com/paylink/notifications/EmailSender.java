package com.paylink.notifications;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mock email provider. */
public class EmailSender implements NotificationSender {

private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

@Override
public void send(Notification notification) {
log.info("EMAIL to {}: {}", notification.recipient(), notification.message());
}
}