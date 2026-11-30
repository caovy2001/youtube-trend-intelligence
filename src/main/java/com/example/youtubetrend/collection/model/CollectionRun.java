package com.example.youtubetrend.collection.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "collection_runs")
public class CollectionRun {
    @Id private UUID id;
    @Column(name = "channel_id", nullable = false) private UUID channelId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 40) private CollectionStatus status;
    @Column(name = "rounds_executed", nullable = false) private int roundsExecuted;
    @Column(name = "keywords_searched", nullable = false) private int keywordsSearched;
    @Column(name = "videos_found", nullable = false) private int videosFound;
    @Column(name = "videos_qualified", nullable = false) private int videosQualified;
    @Column(name = "failure_reason", length = 1000) private String failureReason;
    @Column(name = "started_at", nullable = false) private OffsetDateTime startedAt;
    @Column(name = "completed_at") private OffsetDateTime completedAt;

    protected CollectionRun() {}
    public CollectionRun(UUID channelId) {
        this.id = UUID.randomUUID(); this.channelId = channelId;
        this.status = CollectionStatus.EXHAUSTED; this.startedAt = OffsetDateTime.now();
    }
    public void finish(CollectionStatus status, int rounds, int searched, int found, int qualified) {
        this.status = status; this.roundsExecuted = rounds; this.keywordsSearched = searched;
        this.videosFound = found; this.videosQualified = qualified; this.completedAt = OffsetDateTime.now();
    }
    public void fail(String reason, int rounds, int searched, int found, int qualified) {
        this.failureReason = reason; finish(CollectionStatus.FAILED, rounds, searched, found, qualified);
    }
    public UUID getId() { return id; }
    public UUID getChannelId() { return channelId; }
    public CollectionStatus getStatus() { return status; }
    public int getRoundsExecuted() { return roundsExecuted; }
    public int getKeywordsSearched() { return keywordsSearched; }
    public int getVideosFound() { return videosFound; }
    public int getVideosQualified() { return videosQualified; }
    public String getFailureReason() { return failureReason; }
    public OffsetDateTime getStartedAt() { return startedAt; }
    public OffsetDateTime getCompletedAt() { return completedAt; }
}
