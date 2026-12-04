ALTER TABLE call_sessions ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
ALTER TABLE call_sessions ADD COLUMN connected_at TIMESTAMPTZ;
ALTER TABLE call_sessions ADD COLUMN ended_at TIMESTAMPTZ;
ALTER TABLE call_sessions ADD COLUMN outcome VARCHAR(16);
ALTER TABLE call_sessions ADD COLUMN chat_event_published BOOLEAN NOT NULL DEFAULT TRUE;
-- Historical calls have no reliable connection/duration evidence; leave them untouched.
CREATE INDEX idx_call_chat_event_pending ON call_sessions(updated_at)
 WHERE chat_event_published = FALSE AND state IN ('ENDED', 'DECLINED', 'EXPIRED');
