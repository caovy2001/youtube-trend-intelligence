package com.example.youtubetrend.script.dto;

import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.service.GeneratedScript;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record VideoScriptResponse(
    UUID id, UUID opportunityId, UUID channelId, UUID analysisId, UUID collectedVideoId,
    VideoFormat format, int version, int targetDurationSeconds, String title, String hook,
    List<GeneratedScript.Section> sections, String closing, List<String> researchNotes,
    String provider, String providerModel, String status, OffsetDateTime createdAt,
    String evidenceNotice, String sourceVideoUrl
) {
    public static VideoScriptResponse from(VideoScript script, ObjectMapper mapper, String sourceUrl) {
        try {
            List<GeneratedScript.Section> sections =
                mapper.readValue(script.getSectionsJson(), new TypeReference<>() {});
            List<String> notes = mapper.readValue(script.getResearchNotesJson(), new TypeReference<>() {});
            return new VideoScriptResponse(script.getId(), script.getOpportunityId(), script.getChannelId(),
                script.getAnalysisId(), script.getCollectedVideoId(), script.getFormat(), script.getVersion(),
                script.getTargetDurationSeconds(), script.getTitle(), script.getHook(), sections,
                script.getClosing(), notes, script.getProvider(), script.getProviderModel(),
                script.getStatus(), script.getCreatedAt(),
                "Draft based on public metadata and saved analysis only; source video/transcript was not reviewed. Verify research notes before publication.",
                sourceUrl);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not read stored script", ex);
        }
    }
}