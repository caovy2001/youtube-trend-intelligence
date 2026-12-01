CREATE TABLE asset_plans (
    id UUID PRIMARY KEY,
    script_id UUID NOT NULL REFERENCES video_scripts(id) ON DELETE CASCADE,
    channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
    opportunity_id UUID NOT NULL REFERENCES content_opportunities(id) ON DELETE CASCADE,
    collected_video_id UUID NOT NULL REFERENCES collected_videos(id) ON DELETE CASCADE,
    plan_version INTEGER NOT NULL,
    video_format VARCHAR(30) NOT NULL,
    aspect_ratio VARCHAR(10) NOT NULL,
    assets_json TEXT NOT NULL,
    research_notes_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_asset_plan_script_version UNIQUE(script_id, plan_version)
);
CREATE INDEX idx_asset_plans_script_created ON asset_plans(script_id, created_at DESC);