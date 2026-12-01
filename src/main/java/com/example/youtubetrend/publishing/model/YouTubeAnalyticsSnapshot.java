package com.example.youtubetrend.publishing.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="youtube_analytics_snapshots", uniqueConstraints=@UniqueConstraint(name="uq_youtube_analytics_project_date", columnNames={"video_project_id","report_date"}))
public class YouTubeAnalyticsSnapshot {
    @Id private UUID id;
    @Column(name="video_project_id", nullable=false) private UUID videoProjectId;
    @Column(name="youtube_video_id", nullable=false, length=40) private String youtubeVideoId;
    @Column(name="report_date", nullable=false) private LocalDate reportDate;
    @Column(nullable=false) private long views;
    @Column(name="estimated_minutes_watched", nullable=false) private double estimatedMinutesWatched;
    @Column(name="average_view_duration_seconds", nullable=false) private double averageViewDurationSeconds;
    @Column(nullable=false) private long likes;
    @Column(nullable=false) private long comments;
    @Column(nullable=false) private long shares;
    @Column(name="subscribers_gained", nullable=false) private long subscribersGained;
    @Column(name="subscribers_lost", nullable=false) private long subscribersLost;
    @Column(name="fetched_at", nullable=false) private OffsetDateTime fetchedAt;
    protected YouTubeAnalyticsSnapshot() {}
    public YouTubeAnalyticsSnapshot(UUID projectId,String videoId,LocalDate date,long views,double minutes,double duration,long likes,long comments,long shares,long gained,long lost) {
        id=UUID.randomUUID();videoProjectId=projectId;youtubeVideoId=videoId;reportDate=date;this.views=views;
        estimatedMinutesWatched=minutes;averageViewDurationSeconds=duration;this.likes=likes;this.comments=comments;
        this.shares=shares;subscribersGained=gained;subscribersLost=lost;fetchedAt=OffsetDateTime.now();
    }
    public UUID getId(){return id;} public UUID getVideoProjectId(){return videoProjectId;} public String getYoutubeVideoId(){return youtubeVideoId;}
    public LocalDate getReportDate(){return reportDate;} public long getViews(){return views;}
    public double getEstimatedMinutesWatched(){return estimatedMinutesWatched;} public double getAverageViewDurationSeconds(){return averageViewDurationSeconds;}
    public long getLikes(){return likes;} public long getComments(){return comments;} public long getShares(){return shares;}
    public long getSubscribersGained(){return subscribersGained;} public long getSubscribersLost(){return subscribersLost;}
    public OffsetDateTime getFetchedAt(){return fetchedAt;}
}
