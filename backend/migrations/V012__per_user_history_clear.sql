ALTER TABLE conversation_members
    ADD COLUMN IF NOT EXISTS cleared_before_message_id BIGINT;

COMMENT ON COLUMN conversation_members.cleared_before_message_id IS
    'Per-user history clear boundary; existing messages are hidden through message_hidden, without deleting peer history.';
