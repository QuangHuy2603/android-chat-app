-- Additive only. Apply transactionally to the verified QA database.
ALTER TABLE users ADD COLUMN personal_information JSONB NOT NULL DEFAULT '{}'::jsonb;
ALTER TABLE users ADD CONSTRAINT users_personal_information_object CHECK (jsonb_typeof(personal_information) = 'object');
