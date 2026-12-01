CREATE TABLE youtube_feedback_reports (
    id UUID PRIMARY KEY,
    video_project_id UUID NOT NULL REFERENCES video_projects(id) ON DELETE CASCADE,
    report_version INTEGER NOT NULL,
    report_status VARCHAR(30) NOT NULL,
    comparison_start DATE NOT NULL,
    comparison_end DATE NOT NULL,
    metrics_json TEXT NOT NULL,
    insights_json TEXT NOT NULL,
    recommendations_json TEXT NOT NULL,
    context_json TEXT NOT NULL,
    generated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_youtube_feedback_project_version UNIQUE(video_project_id, report_version)
);
CREATE INDEX idx_youtube_feedback_project_generated ON youtube_feedback_reports(video_project_id, generated_at DESC);
