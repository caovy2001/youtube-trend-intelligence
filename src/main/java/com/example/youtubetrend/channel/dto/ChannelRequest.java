package com.example.youtubetrend.channel.dto;

import com.example.youtubetrend.channel.model.VideoFormat;
import jakarta.validation.constraints.*;
import java.util.Set;

public record ChannelRequest(
    @NotBlank @Size(max = 160) String name,
    @NotBlank @Size(max = 200) String niche,
    @Size(max = 4000) String description,
    @Min(1) @Max(100) Integer targetAgeMin,
    @Min(1) @Max(100) Integer targetAgeMax,
    @NotBlank @Size(max = 40) String targetLanguage,
    @NotBlank @Size(max = 100) String targetMarket,
    @Min(1) @Max(1440) Integer targetDurationMin,
    @Min(1) @Max(1440) Integer targetDurationMax,
    Set<@NotBlank @Size(max = 120) String> contentPillars,
    Set<VideoFormat> videoFormats
) {
    @AssertTrue(message = "targetAgeMin must be <= targetAgeMax")
    public boolean isAgeRangeValid() {
        return targetAgeMin == null || targetAgeMax == null || targetAgeMin <= targetAgeMax;
    }
    @AssertTrue(message = "targetDurationMin must be <= targetDurationMax")
    public boolean isDurationRangeValid() {
        return targetDurationMin == null || targetDurationMax == null
            || targetDurationMin <= targetDurationMax;
    }
}
