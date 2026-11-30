CREATE TABLE channels (
    id UUID PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    niche VARCHAR(200) NOT NULL,
    description TEXT,
    target_age_min INTEGER,
    target_age_max INTEGER,
    target_language VARCHAR(40) NOT NULL,
    target_market VARCHAR(100) NOT NULL,
    target_duration_min INTEGER,
    target_duration_max INTEGER,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE channel_content_pillars (
    channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
    pillar VARCHAR(120) NOT NULL,
    PRIMARY KEY (channel_id, pillar)
);
CREATE TABLE channel_video_formats (
    channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
    video_format VARCHAR(40) NOT NULL,
    PRIMARY KEY (channel_id, video_format)
);
CREATE TABLE keywords (
    id UUID PRIMARY KEY,
    channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
    text VARCHAR(300) NOT NULL,
    normalized_text VARCHAR(300) NOT NULL,
    keyword_type VARCHAR(40) NOT NULL,
    source VARCHAR(40) NOT NULL,
    status VARCHAR(40) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_keyword_per_channel UNIQUE (channel_id, normalized_text)
);
CREATE INDEX idx_keywords_channel ON keywords(channel_id);
