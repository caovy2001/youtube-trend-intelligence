CREATE TABLE creator_voiceover_selections (
    id UUID PRIMARY KEY,
    video_project_id UUID NOT NULL REFERENCES video_projects(id) ON DELETE CASCADE,
    creator_media_id UUID NOT NULL REFERENCES creator_media(id) ON DELETE RESTRICT,
    selected_at TIMESTAMP WITH TIME ZONE NOT NULL,
    selection_source VARCHAR(30) NOT NULL
);
CREATE INDEX idx_voiceover_selection_project ON creator_voiceover_selections(video_project_id, selected_at DESC);
