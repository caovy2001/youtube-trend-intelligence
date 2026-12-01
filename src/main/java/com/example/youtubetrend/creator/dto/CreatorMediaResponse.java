package com.example.youtubetrend.creator.dto;

import com.example.youtubetrend.creator.model.CreatorMedia;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CreatorMediaResponse(UUID id, UUID assetPlanId, int itemSequence, String category,
    String originalFilename, String mimeType, long byteSize, String sha256, String reviewStatus,
    String reviewNote, OffsetDateTime reviewedAt, OffsetDateTime createdAt) {
    public static CreatorMediaResponse from(CreatorMedia media) {
        return new CreatorMediaResponse(media.getId(), media.getAssetPlanId(), media.getItemSequence(),
            media.getCategory(), media.getOriginalFilename(), media.getMimeType(), media.getByteSize(),
            media.getSha256(), media.getReviewStatus(), media.getReviewNote(), media.getReviewedAt(), media.getCreatedAt());
    }
}
