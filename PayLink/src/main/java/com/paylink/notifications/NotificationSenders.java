package com.paylink.notifications;

import java.util.Map;
import org.springframework.stereotype.Component;

/** Picks the sender for a channel (Factory). Add a real provider here later. */
@Component
public class NotificationSenders {

private final Map<NotificationChannel, NotificationSender> byChannel = Map.of(
NotificationChannel.SMS, new SmsSender(),
NotificationChannel.PUSH, new PushSender(),
NotificationChannel.EMAIL, new EmailSender());

public NotificationSender forChannel(NotificationChannel channel) {
NotificationSender sender = byChannel.get(channel);
if (sender == null) {
throw new IllegalArgumentException("No sender for channel " + channel);
}
return sender;
}
}