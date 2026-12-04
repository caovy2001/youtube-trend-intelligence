package com.example.youtubetrend.stock.dto;

import com.example.youtubetrend.stock.model.StockSelection;
import java.time.OffsetDateTime;
import java.util.UUID;

public record StockSelectionResponse(UUID id,UUID assetPlanId,int itemSequence,String provider,long providerVideoId,
    long providerFileId,String sourceUrl,String previewUrl,String creatorName,String creatorUrl,String downloadUrl,
    int durationSeconds,int width,int height,String quality,String fileType,String reviewStatus,String reviewNote,
    OffsetDateTime createdAt,String attribution) {
    public static StockSelectionResponse from(StockSelection s) {
        String providerLabel = "PIXABAY".equals(s.getProvider()) ? "Pixabay" : "Pexels";
        return new StockSelectionResponse(s.getId(),s.getAssetPlanId(),s.getItemSequence(),s.getProvider(),
            s.getProviderVideoId(),s.getProviderFileId(),s.getSourceUrl(),s.getPreviewUrl(),s.getCreatorName(),
            s.getCreatorUrl(),s.getDownloadUrl(),s.getDurationSeconds(),s.getWidth(),s.getHeight(),s.getQuality(),
            s.getFileType(),s.getReviewStatus(),s.getReviewNote(),s.getCreatedAt(),
            "Video by "+s.getCreatorName()+" on "+providerLabel);
    }
}
