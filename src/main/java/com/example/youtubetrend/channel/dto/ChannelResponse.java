package com.example.youtubetrend.channel.dto;

import com.example.youtubetrend.channel.model.*;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

public record ChannelResponse(
    UUID id, String name, String niche, String description,
    Integer targetAgeMin, Integer targetAgeMax,
    String targetLanguage, String targetMarket,
    Integer targetDurationMin, Integer targetDurationMax,
    Set<String> contentPillars, Set<VideoFormat> videoFormats,
    OffsetDateTime createdAt, OffsetDateTime updatedAt
) {
    public static ChannelResponse from(Channel c) {
        return new ChannelResponse(c.getId(), c.getName(), c.getNiche(), c.getDescription(),
            c.getTargetAgeMin(), c.getTargetAgeMax(), c.getTargetLanguage(), c.getTargetMarket(),
            c.getTargetDurationMin(), c.getTargetDurationMax(), c.getContentPillars(),
            c.getVideoFormats(), c.getCreatedAt(), c.getUpdatedAt());
    }
}
