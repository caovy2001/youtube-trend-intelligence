package com.example.youtubetrend.publishing.dto;

import com.example.youtubetrend.publishing.model.YouTubePublication;
import java.time.OffsetDateTime;
import java.util.UUID;

public record YouTubePublicationResponse(UUID id,UUID videoProjectId,UUID metadataId,String youtubeVideoId,
    String youtubeUrl,String privacyStatus,String status,String errorMessage,OffsetDateTime createdAt,OffsetDateTime uploadedAt){
    public static YouTubePublicationResponse from(YouTubePublication p){
        String url=p.getYoutubeVideoId()==null?null:"https://www.youtube.com/watch?v="+p.getYoutubeVideoId();
        return new YouTubePublicationResponse(p.getId(),p.getVideoProjectId(),p.getMetadataId(),p.getYoutubeVideoId(),
            url,p.getPrivacyStatus(),p.getStatus(),p.getErrorMessage(),p.getCreatedAt(),p.getUploadedAt());
    }
}
