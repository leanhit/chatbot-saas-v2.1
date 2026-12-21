ALTER TABLE facebook_connection
    ADD COLUMN token_key_version VARCHAR(32),
    ADD COLUMN token_encryption_rotated_at TIMESTAMP;
