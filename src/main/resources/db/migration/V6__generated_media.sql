CREATE TABLE generated_media (
    id UUID PRIMARY KEY,
    asset_plan_id UUID NOT NULL REFERENCES asset_plans(id) ON DELETE CASCADE,
    item_sequence INTEGER NOT NULL,
    generation_version INTEGER NOT NULL,
    source_prompt TEXT NOT NULL,
    storage_key VARCHAR(500) NOT NULL UNIQUE,
    mime_type VARCHAR(100) NOT NULL,
    byte_size BIGINT NOT NULL,
    provider VARCHAR(40) NOT NULL,
    provider_model VARCHAR(120) NOT NULL,
    quality VARCHAR(30) NOT NULL,
    image_size VARCHAR(30) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_generated_media_version UNIQUE(asset_plan_id, item_sequence, generation_version)
);
CREATE INDEX idx_generated_media_plan_created ON generated_media(asset_plan_id, created_at DESC);