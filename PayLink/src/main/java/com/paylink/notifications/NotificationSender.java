package com.paylink.notifications;

@FunctionalInterface
public interface NotificationSender {

    void send(Notification notification);
}