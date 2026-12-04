ALTER TABLE call_sessions ADD COLUMN revision BIGINT NOT NULL DEFAULT 1;
ALTER TABLE call_sessions ADD COLUMN expires_at TIMESTAMPTZ;
ALTER TABLE call_sessions ADD COLUMN declined_participant_ids JSONB NOT NULL DEFAULT '[]'::jsonb;

UPDATE call_sessions SET state='ENDED', active_participant_ids='[]'::jsonb,
 revision=revision+1, updated_at=NOW()
 WHERE state NOT IN ('ENDED','DECLINED','EXPIRED');

CREATE UNIQUE INDEX idx_one_active_group_call ON call_sessions(conversation_id)
 WHERE mode='GROUP' AND state IN ('RINGING','ACCEPTED','ACTIVE');

CREATE TABLE call_participants (
 call_id TEXT NOT NULL REFERENCES call_sessions(call_id) ON DELETE CASCADE,
 user_id BIGINT NOT NULL,
 session_id TEXT,
 state VARCHAR(16) NOT NULL CHECK(state IN ('INVITED','JOINED','DECLINED','LEFT')),
 updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 PRIMARY KEY(call_id,user_id)
);
CREATE UNIQUE INDEX idx_one_joined_call_per_user ON call_participants(user_id) WHERE state='JOINED';
CREATE INDEX idx_call_participants_user ON call_participants(user_id,call_id);
