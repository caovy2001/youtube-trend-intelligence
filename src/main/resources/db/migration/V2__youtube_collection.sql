CREATE TABLE collection_runs (
    id UUID PRIMARY KEY,
    channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
    status VARCHAR(40) NOT NULL,
    rounds_executed INTEGER NOT NULL DEFAULT 0,
    keywords_searched INTEGER NOT NULL DEFAULT 0,
    videos_found INTEGER NOT NULL DEFAULT 0,
    videos_qualified INTEGER NOT NULL DEFAULT 0,
    failure_reason VARCHAR(1000),
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_collection_runs_channel ON collection_runs(channel_id, started_at DESC);

CREATE TABLE collected_videos (
    id UUID PRIMARY KEY,
    channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
    collection_run_id UUID NOT NULL REFERENCES collection_runs(id) ON DELETE CASCADE,
    youtube_video_id VARCHAR(32) NOT NULL,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    channel_title VARCHAR(200),
    published_at TIMESTAMP WITH TIME ZONE,
    thumbnail_url VARCHAR(1000),
    video_url VARCHAR(500) NOT NULL,
    view_count BIGINT NOT NULL DEFAULT 0,
    like_count BIGINT NOT NULL DEFAULT 0,
    comment_count BIGINT NOT NULL DEFAULT 0,
    duration_seconds BIGINT NOT NULL DEFAULT 0,
    views_per_day DOUBLE PRECISION NOT NULL DEFAULT 0,
    engagement_rate DOUBLE PRECISION NOT NULL DEFAULT 0,
    opportunity_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    matched_keyword VARCHAR(300),
    collected_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_video_per_collection_run UNIQUE (collection_run_id, youtube_video_id)
);
CREATE INDEX idx_collected_videos_channel_score ON collected_videos(channel_id, opportunity_score DESC);
CREATE INDEX idx_collected_videos_run_score ON collected_videos(collection_run_id, opportunity_score DESC);
