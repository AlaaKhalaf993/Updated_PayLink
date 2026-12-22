ALTER TABLE notifications
ADD COLUMN event_id UUID;

ALTER TABLE notifications
ADD CONSTRAINT uq_notification_event
UNIQUE (event_id);