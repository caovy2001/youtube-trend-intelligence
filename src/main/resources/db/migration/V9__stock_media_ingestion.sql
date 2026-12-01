ALTER TABLE stock_selections
    ADD COLUMN storage_key VARCHAR(500),
    ADD COLUMN stored_content_type VARCHAR(100),
    ADD COLUMN byte_size BIGINT,
    ADD COLUMN sha256 VARCHAR(64),
    ADD COLUMN downloaded_at TIMESTAMP WITH TIME ZONE;
