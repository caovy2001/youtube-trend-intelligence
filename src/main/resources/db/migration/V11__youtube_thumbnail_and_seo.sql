ALTER TABLE generated_media ADD COLUMN media_type VARCHAR(30) NOT NULL DEFAULT 'ASSET';

CREATE TABLE video_packaging (
    id UUID PRIMARY KEY,
    asset_plan_id UUID NOT NULL REFERENCES asset_plans(id) ON DELETE CASCADE,
    metadata_version INTEGER NOT NULL,
    title VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    tags_json TEXT NOT NULL,
    hashtags_json TEXT NOT NULL,
    pinned_comment TEXT,
    thumbnail_media_id UUID REFERENCES generated_media(id),
    provider VARCHAR(40) NOT NULL,
    provider_model VARCHAR(120) NOT NULL,
    review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    review_note TEXT,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_video_packaging_version UNIQUE(asset_plan_id,metadata_version)
);
CREATE INDEX idx_video_packaging_plan_created ON video_packaging(asset_plan_id,created_at DESC);
