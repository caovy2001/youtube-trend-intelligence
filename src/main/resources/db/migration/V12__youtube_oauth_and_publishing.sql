CREATE TABLE youtube_oauth_states (
    id UUID PRIMARY KEY,
    state_value VARCHAR(100) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_youtube_oauth_states_expires ON youtube_oauth_states(expires_at);

CREATE TABLE youtube_credentials (
    id UUID PRIMARY KEY,
    refresh_token_encrypted TEXT NOT NULL,
    connected_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE youtube_publications (
    id UUID PRIMARY KEY,
    video_project_id UUID NOT NULL UNIQUE REFERENCES video_projects(id) ON DELETE CASCADE,
    metadata_id UUID NOT NULL REFERENCES video_packaging(id),
    youtube_video_id VARCHAR(40),
    privacy_status VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    uploaded_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_youtube_publications_status ON youtube_publications(status);
