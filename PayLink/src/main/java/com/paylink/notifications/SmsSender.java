
package com.paylink.notifications;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mock SMS provider: Phase 2 has no real gateway, so it logs the message. */
public class SmsSender implements NotificationSender {

private static final Logger log = LoggerFactory.getLogger(SmsSender.class);

@Override
public void send(Notification notification) {
log.info("SMS to {}: {}", notification.recipient(), notification.message());
}
}