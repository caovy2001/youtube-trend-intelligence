package com.example.youtubetrend.collection.dto;

import com.example.youtubetrend.collection.model.CollectedVideo;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CollectedVideoResponse(UUID id, String youtubeVideoId, String title, String description,
        String channelTitle, OffsetDateTime publishedAt, String thumbnailUrl, String videoUrl,
        long viewCount, long likeCount, long commentCount, long durationSeconds,
        double viewsPerDay, double engagementRate, double opportunityScore, String matchedKeyword) {
    public static CollectedVideoResponse from(CollectedVideo video) {
        return new CollectedVideoResponse(video.getId(), video.getYoutubeVideoId(), video.getTitle(),
                video.getDescription(), video.getChannelTitle(), video.getPublishedAt(), video.getThumbnailUrl(),
                video.getVideoUrl(), video.getViewCount(), video.getLikeCount(), video.getCommentCount(),
                video.getDurationSeconds(), video.getViewsPerDay(), video.getEngagementRate(),
                video.getOpportunityScore(), video.getMatchedKeyword());
    }
}
