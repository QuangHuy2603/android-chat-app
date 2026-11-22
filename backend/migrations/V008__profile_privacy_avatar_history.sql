-- Additive migration. Run transactionally only after verifying the QA database.
ALTER TABLE user_blocks ADD COLUMN messages_blocked BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE user_blocks ADD COLUMN calls_blocked BOOLEAN NOT NULL DEFAULT TRUE;
CREATE TABLE user_avatar_history (
 id BIGSERIAL PRIMARY KEY,
 user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 avatar_url TEXT NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 UNIQUE(user_id,avatar_url)
);
INSERT INTO user_avatar_history(user_id,avatar_url)
 SELECT id,avatar_url FROM users WHERE avatar_url IS NOT NULL AND avatar_url<>''
 ON CONFLICT(user_id,avatar_url) DO NOTHING;
