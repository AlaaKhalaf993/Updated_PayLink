-- V3: a notification row records where it was sent and why it ended UNDELIVERED.
ALTER TABLE notifications ADD COLUMN recipient VARCHAR(255);

ALTER TABLE notifications ADD COLUMN failure_reason VARCHAR(255);