package com.example.youtubetrend.collection.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "collected_videos", uniqueConstraints = @UniqueConstraint(name = "uq_collected_video_channel", columnNames = {"collection_run_id", "youtube_video_id"}))
public class CollectedVideo {
    @Id private UUID id;
    @Column(name = "channel_id", nullable = false) private UUID channelId;
    @Column(name = "collection_run_id", nullable = false) private UUID collectionRunId;
    @Column(name = "youtube_video_id", nullable = false, length = 32) private String youtubeVideoId;
    @Column(nullable = false, length = 500) private String title;
    @Column(columnDefinition = "text") private String description;
    @Column(name = "channel_title", length = 200) private String channelTitle;
    @Column(name = "published_at") private OffsetDateTime publishedAt;
    @Column(name = "thumbnail_url", length = 1000) private String thumbnailUrl;
    @Column(name = "video_url", nullable = false, length = 500) private String videoUrl;
    @Column(name = "view_count", nullable = false) private long viewCount;
    @Column(name = "like_count", nullable = false) private long likeCount;
    @Column(name = "comment_count", nullable = false) private long commentCount;
    @Column(name = "duration_seconds", nullable = false) private long durationSeconds;
    @Column(name = "views_per_day", nullable = false) private double viewsPerDay;
    @Column(name = "engagement_rate", nullable = false) private double engagementRate;
    @Column(name = "opportunity_score", nullable = false) private double opportunityScore;
    @Column(name = "matched_keyword", length = 300) private String matchedKeyword;
    @Column(name = "collected_at", nullable = false) private OffsetDateTime collectedAt;

    protected CollectedVideo() {}
    public CollectedVideo(UUID channelId, UUID runId, String videoId, String title, String description,
                          String channelTitle, OffsetDateTime publishedAt, String thumbnailUrl,
                          long views, long likes, long comments, long durationSeconds,
                          double viewsPerDay, double engagementRate, double score, String keyword) {
        this.id = UUID.randomUUID(); this.channelId = channelId; this.collectionRunId = runId;
        this.youtubeVideoId = videoId; this.title = title; this.description = description;
        this.channelTitle = channelTitle; this.publishedAt = publishedAt; this.thumbnailUrl = thumbnailUrl;
        this.videoUrl = "https://www.youtube.com/watch?v=" + videoId;
        this.viewCount = views; this.likeCount = likes; this.commentCount = comments;
        this.durationSeconds = durationSeconds; this.viewsPerDay = viewsPerDay;
        this.engagementRate = engagementRate; this.opportunityScore = score;
        this.matchedKeyword = keyword; this.collectedAt = OffsetDateTime.now();
    }
    public UUID getId() { return id; }
    public UUID getChannelId() { return channelId; }
    public UUID getCollectionRunId() { return collectionRunId; }
    public String getYoutubeVideoId() { return youtubeVideoId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getChannelTitle() { return channelTitle; }
    public OffsetDateTime getPublishedAt() { return publishedAt; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public String getVideoUrl() { return videoUrl; }
    public long getViewCount() { return viewCount; }
    public long getLikeCount() { return likeCount; }
    public long getCommentCount() { return commentCount; }
    public long getDurationSeconds() { return durationSeconds; }
    public double getViewsPerDay() { return viewsPerDay; }
    public double getEngagementRate() { return engagementRate; }
    public double getOpportunityScore() { return opportunityScore; }
    public String getMatchedKeyword() { return matchedKeyword; }
    public OffsetDateTime getCollectedAt() { return collectedAt; }
}
