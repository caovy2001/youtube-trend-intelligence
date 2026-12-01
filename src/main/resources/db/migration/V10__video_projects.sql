CREATE TABLE video_projects (
    id UUID PRIMARY KEY,
    asset_plan_id UUID NOT NULL UNIQUE REFERENCES asset_plans(id),
    voiceover_key VARCHAR(500),
    output_key VARCHAR(500),
    duration_seconds INTEGER,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    rendered_at TIMESTAMP WITH TIME ZONE
);
