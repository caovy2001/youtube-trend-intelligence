CREATE TABLE creator_media (
    id UUID PRIMARY KEY,
    asset_plan_id UUID NOT NULL REFERENCES asset_plans(id) ON DELETE CASCADE,
    item_sequence INTEGER NOT NULL,
    category VARCHAR(30) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    byte_size BIGINT NOT NULL,
    sha256 VARCHAR(64) NOT NULL,
    storage_key VARCHAR(500) NOT NULL UNIQUE,
    review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    review_note TEXT,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_creator_media_retry UNIQUE(asset_plan_id, item_sequence, category, sha256)
);
CREATE INDEX idx_creator_media_plan_item ON creator_media(asset_plan_id, item_sequence, created_at DESC);
