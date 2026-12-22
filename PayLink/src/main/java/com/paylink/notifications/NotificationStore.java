package com.paylink.notifications;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Writes notification rows in their own transaction, after the payment one is done. */
@Component
public class NotificationStore {

private final NotificationRepository repository;

public NotificationStore(NotificationRepository repository) {
this.repository = repository;
}

@Transactional(propagation = Propagation.REQUIRES_NEW)
public Notification savePending(Notification notification) {
return repository.save(notification);
}

@Transactional(propagation = Propagation.REQUIRES_NEW)
public Notification saveResult(Notification notification) {
return repository.save(notification);
}
}