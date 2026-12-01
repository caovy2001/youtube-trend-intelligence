package com.example.youtubetrend.script.dto;

import com.example.youtubetrend.channel.model.VideoFormat;
import jakarta.validation.constraints.*;

public record ScriptGenerationRequest(
    @NotNull VideoFormat format,
    @Min(15) @Max(900) Integer targetDurationSeconds,
    @Size(max = 200) String tone
) {}