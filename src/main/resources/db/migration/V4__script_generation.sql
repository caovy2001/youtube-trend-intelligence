CREATE TABLE video_scripts (
    id UUID PRIMARY KEY,
    opportunity_id UUID NOT NULL REFERENCES content_opportunities(id) ON DELETE CASCADE,
    channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
    analysis_id UUID NOT NULL REFERENCES video_analyses(id) ON DELETE CASCADE,
    collected_video_id UUID NOT NULL REFERENCES collected_videos(id) ON DELETE CASCADE,
    video_format VARCHAR(30) NOT NULL,
    script_version INTEGER NOT NULL,
    target_duration_seconds INTEGER NOT NULL,
    title VARCHAR(300) NOT NULL,
    hook VARCHAR(2000) NOT NULL,
    sections_json TEXT NOT NULL,
    closing_text TEXT NOT NULL,
    research_notes_json TEXT NOT NULL,
    provider VARCHAR(40) NOT NULL,
    provider_model VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_script_opportunity_format_version UNIQUE(opportunity_id, video_format, script_version)
);
CREATE INDEX idx_scripts_opportunity_created ON video_scripts(opportunity_id, created_at DESC);