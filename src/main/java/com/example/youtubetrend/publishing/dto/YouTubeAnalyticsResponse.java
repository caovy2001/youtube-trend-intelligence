package com.example.youtubetrend.publishing.dto;

import com.example.youtubetrend.publishing.model.YouTubeAnalyticsSnapshot;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record YouTubeAnalyticsResponse(UUID videoProjectId,String youtubeVideoId,LocalDate reportDate,long views,
    double estimatedMinutesWatched,double averageViewDurationSeconds,long likes,long comments,long shares,
    long subscribersGained,long subscribersLost,OffsetDateTime fetchedAt) {
    public static YouTubeAnalyticsResponse from(YouTubeAnalyticsSnapshot s) {
        return new YouTubeAnalyticsResponse(s.getVideoProjectId(),s.getYoutubeVideoId(),s.getReportDate(),s.getViews(),
            s.getEstimatedMinutesWatched(),s.getAverageViewDurationSeconds(),s.getLikes(),s.getComments(),s.getShares(),
            s.getSubscribersGained(),s.getSubscribersLost(),s.getFetchedAt());
    }
}
