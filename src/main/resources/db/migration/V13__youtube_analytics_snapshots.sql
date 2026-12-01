CREATE TABLE youtube_analytics_snapshots (
    id UUID PRIMARY KEY,
    video_project_id UUID NOT NULL REFERENCES video_projects(id) ON DELETE CASCADE,
    youtube_video_id VARCHAR(40) NOT NULL,
    report_date DATE NOT NULL,
    views BIGINT NOT NULL DEFAULT 0,
    estimated_minutes_watched DOUBLE PRECISION NOT NULL DEFAULT 0,
    average_view_duration_seconds DOUBLE PRECISION NOT NULL DEFAULT 0,
    likes BIGINT NOT NULL DEFAULT 0,
    comments BIGINT NOT NULL DEFAULT 0,
    shares BIGINT NOT NULL DEFAULT 0,
    subscribers_gained BIGINT NOT NULL DEFAULT 0,
    subscribers_lost BIGINT NOT NULL DEFAULT 0,
    fetched_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_youtube_analytics_project_date UNIQUE(video_project_id, report_date)
);
CREATE INDEX idx_youtube_analytics_video_date ON youtube_analytics_snapshots(youtube_video_id, report_date);
