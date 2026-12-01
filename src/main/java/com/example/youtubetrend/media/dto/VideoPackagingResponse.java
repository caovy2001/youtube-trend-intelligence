package com.example.youtubetrend.media.dto;

import com.example.youtubetrend.media.model.VideoPackaging;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record VideoPackagingResponse(UUID id,UUID assetPlanId,int version,String title,String description,
    List<String> tags,List<String> hashtags,String pinnedComment,UUID thumbnailMediaId,String provider,
    String model,String reviewStatus,String reviewNote,OffsetDateTime reviewedAt,OffsetDateTime createdAt) {
    public static VideoPackagingResponse from(VideoPackaging p,ObjectMapper mapper) {
        try{return new VideoPackagingResponse(p.getId(),p.getAssetPlanId(),p.getVersion(),p.getTitle(),p.getDescription(),
            mapper.readValue(p.getTagsJson(),new TypeReference<>(){}),mapper.readValue(p.getHashtagsJson(),new TypeReference<>(){}),
            p.getPinnedComment(),p.getThumbnailMediaId(),p.getProvider(),p.getProviderModel(),p.getReviewStatus(),
            p.getReviewNote(),p.getReviewedAt(),p.getCreatedAt());}
        catch(Exception ex){throw new IllegalStateException("Could not read video metadata",ex);}
    }
}
