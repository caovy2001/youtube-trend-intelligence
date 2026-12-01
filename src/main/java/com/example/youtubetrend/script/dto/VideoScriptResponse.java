package com.example.youtubetrend.script.dto;

import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.script.model.VideoScript;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.UUID;

public record VideoScriptResponse(
    UUID id, UUID opportunityId, UUID channelId, UUID analysisId, UUID collectedVideoId,
    VideoFormat format, int version, int targetDurationSeconds, String title, String hook,
    JsonNode sections, String closing, JsonNode researchNotes, String provider,
    String providerModel, String status, OffsetDateTime createdAt,
    String evidenceNotice, String sourceVideoUrl
) {
    public static VideoScriptResponse from(VideoScript script, ObjectMapper mapper, String sourceUrl) {
        try {
            return new VideoScriptResponse(script.getId(), script.getOpportunityId(), script.getChannelId(),
                script.getAnalysisId(), script.getCollectedVideoId(), script.getFormat(), script.getVersion(),
                script.getTargetDurationSeconds(), script.getTitle(), script.getHook(),
                mapper.readTree(script.getSectionsJson()), script.getClosing(),
                mapper.readTree(script.getResearchNotesJson()), script.getProvider(),
                script.getProviderModel(), script.getStatus(), script.getCreatedAt(),
                "Draft based on public metadata and saved analysis only; source video/transcript was not reviewed. Verify research notes before publication.",
                sourceUrl);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not read stored script", ex);
        }
    }
}