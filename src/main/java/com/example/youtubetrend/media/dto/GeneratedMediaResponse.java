package com.example.youtubetrend.media.dto;

import com.example.youtubetrend.media.model.GeneratedMedia;
import java.time.OffsetDateTime;
import java.util.UUID;

public record GeneratedMediaResponse(
    UUID id, UUID assetPlanId, int itemSequence, int version, String prompt,
    String mimeType, long byteSize, String provider, String model, String quality,
    String size, OffsetDateTime createdAt, String contentUrl, String reviewStatus, String mediaType
) {
    public static GeneratedMediaResponse from(GeneratedMedia media) {
        return new GeneratedMediaResponse(media.getId(), media.getAssetPlanId(),
            media.getItemSequence(), media.getVersion(), media.getPrompt(), media.getMimeType(),
            media.getByteSize(), media.getProvider(), media.getModel(), media.getQuality(),
            media.getImageSize(), media.getCreatedAt(),
            "/api/generated-media/" + media.getId() + "/content", media.getReviewStatus(), media.getMediaType());
    }
}