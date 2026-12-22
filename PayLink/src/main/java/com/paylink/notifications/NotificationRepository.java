package com.paylink.notifications;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

List<Notification> findByPaymentId(UUID paymentId);

List<Notification> findByStatus(NotificationStatus status);

/** True when this payment event was already turned into a notification. */
boolean existsByEventId(UUID eventId);
}