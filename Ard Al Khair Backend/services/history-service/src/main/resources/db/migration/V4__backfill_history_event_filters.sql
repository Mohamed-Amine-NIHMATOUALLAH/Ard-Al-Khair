UPDATE history_event
SET action = event_type
WHERE action IS NULL;

UPDATE history_event
SET module = split_part(event_type, '_', 1)
WHERE module IS NULL;
