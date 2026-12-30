-- V61: core_domain_event.dispatched_at means "a real EventDispatchSink accepted
-- the event", and OutboxRetentionJob deletes rows by that column.
--
-- No sink exists yet: every row with dispatch_state = 1 was only logged by the
-- LoggingEventDispatchSink fallback, which stamped dispatched_at all the same and
-- so put data nobody has received (and nobody can rebuild) on the 30-day purge
-- list. Clearing the stamp keeps those rows; dispatch_state stays 1, so they do
-- not come back as backlog.

UPDATE core_domain_event
   SET dispatched_at = NULL
 WHERE dispatch_state = 1
   AND dispatched_at IS NOT NULL;

COMMENT ON COLUMN core_domain_event.dispatched_at IS
    'When a real downstream sink accepted the event; NULL = not delivered to anyone. OutboxRetentionJob purges by this column.';
