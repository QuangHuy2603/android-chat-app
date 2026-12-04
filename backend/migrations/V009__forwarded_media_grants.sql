CREATE TABLE forwarded_media_grants (
    message_id BIGINT PRIMARY KEY REFERENCES messages(id) ON DELETE CASCADE,
    media_id BIGINT NOT NULL REFERENCES media_objects(id),
    conversation_id BIGINT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE
);
CREATE INDEX idx_forwarded_media_grants_media_id ON forwarded_media_grants(media_id);
CREATE INDEX idx_forwarded_media_grants_conversation_id ON forwarded_media_grants(conversation_id);
