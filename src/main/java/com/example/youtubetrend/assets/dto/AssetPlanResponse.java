package com.example.youtubetrend.assets.dto;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.service.AssetItem;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record AssetPlanResponse(
    UUID id, UUID scriptId, UUID channelId, UUID opportunityId, UUID collectedVideoId,
    int version, String format, String aspectRatio, List<AssetItem> assets, List<String> researchNotes,
    String status, OffsetDateTime createdAt, String mediaNotice
) {
    public static AssetPlanResponse from(AssetPlan plan, ObjectMapper mapper) {
        try {
            List<AssetItem> assets = mapper.readValue(plan.getAssetsJson(), new TypeReference<>() {});
            List<String> notes = mapper.readValue(plan.getResearchNotesJson(), new TypeReference<>() {});
            return new AssetPlanResponse(plan.getId(), plan.getScriptId(), plan.getChannelId(),
                plan.getOpportunityId(), plan.getCollectedVideoId(), plan.getVersion(),
                plan.getFormat().name(), plan.getAspectRatio(), assets, notes, plan.getStatus(),
                plan.getCreatedAt(),
                "This is a production brief only. No image, video, audio, or stock media was generated, downloaded, or licensed.");
        } catch (Exception ex) {
            throw new IllegalStateException("Could not read stored asset plan", ex);
        }
    }
}