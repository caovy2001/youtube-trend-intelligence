CREATE TABLE stock_selections (
    id UUID PRIMARY KEY,
    asset_plan_id UUID NOT NULL REFERENCES asset_plans(id) ON DELETE CASCADE,
    item_sequence INTEGER NOT NULL,
    provider VARCHAR(30) NOT NULL,
    provider_video_id BIGINT NOT NULL,
    provider_file_id BIGINT NOT NULL,
    source_url VARCHAR(1000) NOT NULL,
    preview_url VARCHAR(1000),
    creator_name VARCHAR(250) NOT NULL,
    creator_url VARCHAR(1000),
    download_url VARCHAR(1500) NOT NULL,
    duration_seconds INTEGER NOT NULL,
    width INTEGER NOT NULL,
    height INTEGER NOT NULL,
    file_quality VARCHAR(30),
    file_type VARCHAR(100),
    review_status VARCHAR(20) NOT NULL,
    review_note TEXT,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_stock_selection_provider_video UNIQUE(asset_plan_id,item_sequence,provider_video_id,provider_file_id)
);
CREATE INDEX idx_stock_selections_plan_created ON stock_selections(asset_plan_id,created_at DESC);