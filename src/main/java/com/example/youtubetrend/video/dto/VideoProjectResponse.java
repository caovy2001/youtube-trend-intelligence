package com.example.youtubetrend.video.dto;

import com.example.youtubetrend.video.model.VideoProject;
import java.time.OffsetDateTime;
import java.util.UUID;

public record VideoProjectResponse(UUID id,UUID assetPlanId,String status,String outputKey,
    Integer durationSeconds,OffsetDateTime renderedAt) {
    public static VideoProjectResponse from(VideoProject p){return new VideoProjectResponse(p.getId(),p.getAssetPlanId(),
        p.getStatus(),p.getOutputKey(),p.getDurationSeconds(),p.getRenderedAt());}
}
