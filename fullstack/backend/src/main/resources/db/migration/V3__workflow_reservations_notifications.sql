CREATE TABLE IF NOT EXISTS busnexus.reservations (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    stop_id BIGINT NOT NULL,
    route_id BIGINT,
    scheduled_start_time TIMESTAMPTZ NOT NULL,
    status VARCHAR(30) NOT NULL,
    reminder_queued_at TIMESTAMPTZ,
    missed_checkin_notified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_reservations_user FOREIGN KEY (user_id) REFERENCES busnexus.users(id) ON DELETE CASCADE,
    CONSTRAINT fk_reservations_stop FOREIGN KEY (stop_id) REFERENCES busnexus.stops(id) ON DELETE CASCADE,
    CONSTRAINT fk_reservations_route FOREIGN KEY (route_id) REFERENCES busnexus.routes(id) ON DELETE SET NULL,
    CONSTRAINT ck_reservations_status CHECK (status IN ('RESERVED', 'MISSED'))
);
CREATE INDEX IF NOT EXISTS idx_reservations_user_created ON busnexus.reservations(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reservations_status_schedule ON busnexus.reservations(status, scheduled_start_time);

ALTER TABLE busnexus.notification_preferences
    DROP COLUMN IF EXISTS missed_checkin_after_minutes;

ALTER TABLE busnexus.tasks
    ADD COLUMN IF NOT EXISTS escalation_alert_sent BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE busnexus.workflow_instances
    ADD COLUMN IF NOT EXISTS deadline_at TIMESTAMPTZ;

UPDATE busnexus.workflow_instances wi
SET deadline_at = t.deadline_at
FROM busnexus.tasks t
WHERE wi.task_id = t.id
  AND wi.deadline_at IS NULL;

ALTER TABLE busnexus.workflow_instances
    ALTER COLUMN deadline_at SET NOT NULL;

INSERT INTO busnexus.reservations(user_id, stop_id, route_id, scheduled_start_time, status, reminder_queued_at, missed_checkin_notified, created_at, updated_at)
SELECT u.id, s.id, r.id, NOW() + INTERVAL '30 minutes', 'RESERVED', NULL, FALSE, NOW() - INTERVAL '10 minutes', NOW() - INTERVAL '10 minutes'
FROM busnexus.users u
JOIN busnexus.stops s ON s.stop_name = 'Central Park Stop'
JOIN busnexus.routes r ON r.route_number = '12'
WHERE u.username = 'passenger01'
  AND NOT EXISTS (
      SELECT 1
      FROM busnexus.reservations existing
      WHERE existing.user_id = u.id
        AND existing.stop_id = s.id
        AND existing.route_id = r.id
  );

COMMENT ON TABLE busnexus.reservations IS 'Passenger reservation and check-in records created from search results.';
COMMENT ON COLUMN busnexus.reservations.scheduled_start_time IS 'Scheduled service start time used for reminder and missed check-in logic.';
COMMENT ON COLUMN busnexus.reservations.reminder_queued_at IS 'Timestamp when the reminder event was first queued to RabbitMQ.';
COMMENT ON COLUMN busnexus.reservations.missed_checkin_notified IS 'True once the fixed five-minute missed check-in message has been generated.';
COMMENT ON COLUMN busnexus.tasks.escalation_alert_sent IS 'Prevents duplicate 24 hour timeout escalation alerts for the same task.';
COMMENT ON COLUMN busnexus.workflow_instances.deadline_at IS 'Copied from the task review deadline and used for workflow progress reporting.';
