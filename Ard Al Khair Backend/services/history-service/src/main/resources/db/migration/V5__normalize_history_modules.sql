UPDATE history_event SET module = lower(module) WHERE module IS NOT NULL;
