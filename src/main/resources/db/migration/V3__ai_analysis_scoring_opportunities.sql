CREATE TABLE video_analyses (
 id UUID PRIMARY KEY,
 channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
 collection_run_id UUID NOT NULL REFERENCES collection_runs(id) ON DELETE CASCADE,
 collected_video_id UUID NOT NULL REFERENCES collected_videos(id) ON DELETE CASCADE,
 topic VARCHAR(300) NOT NULL,
 summary TEXT,
 audience_fit VARCHAR(1000),
 hook VARCHAR(1000),
 content_angle VARCHAR(1000),
 format_suggestion VARCHAR(200),
 evidence_json TEXT,
 analysis_provider VARCHAR(40),
 created_at TIMESTAMP WITH TIME ZONE NOT NULL,
 CONSTRAINT uq_analysis_video UNIQUE(collected_video_id)
);
CREATE INDEX idx_video_analyses_run ON video_analyses(collection_run_id);

CREATE TABLE topic_scores (
 id UUID PRIMARY KEY,
 channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
 analysis_id UUID NOT NULL REFERENCES video_analyses(id) ON DELETE CASCADE,
 collected_video_id UUID NOT NULL REFERENCES collected_videos(id) ON DELETE CASCADE,
 demand_score DOUBLE PRECISION NOT NULL,
 velocity_score DOUBLE PRECISION NOT NULL,
 engagement_score DOUBLE PRECISION NOT NULL,
 channel_fit_score DOUBLE PRECISION NOT NULL,
 freshness_score DOUBLE PRECISION NOT NULL,
 total_score DOUBLE PRECISION NOT NULL,
 scoring_details TEXT,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL,
 CONSTRAINT uq_topic_score_analysis UNIQUE(analysis_id)
);
CREATE INDEX idx_topic_scores_channel_total ON topic_scores(channel_id,total_score DESC);

CREATE TABLE content_opportunities (
 id UUID PRIMARY KEY,
 channel_id UUID NOT NULL REFERENCES channels(id) ON DELETE CASCADE,
 collection_run_id UUID NOT NULL REFERENCES collection_runs(id) ON DELETE CASCADE,
 analysis_id UUID NOT NULL REFERENCES video_analyses(id) ON DELETE CASCADE,
 topic_score_id UUID NOT NULL REFERENCES topic_scores(id) ON DELETE CASCADE,
 collected_video_id UUID NOT NULL REFERENCES collected_videos(id) ON DELETE CASCADE,
 title VARCHAR(300) NOT NULL,
 rationale TEXT,
 suggested_hook VARCHAR(1000),
 suggested_angle VARCHAR(1000),
 score DOUBLE PRECISION NOT NULL,
 review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
 review_note VARCHAR(2000),
 reviewed_at TIMESTAMP WITH TIME ZONE,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL,
 CONSTRAINT uq_opportunity_video UNIQUE(collected_video_id)
);
CREATE INDEX idx_opportunities_channel_score ON content_opportunities(channel_id,score DESC);
CREATE INDEX idx_opportunities_review ON content_opportunities(channel_id,review_status,score DESC);
