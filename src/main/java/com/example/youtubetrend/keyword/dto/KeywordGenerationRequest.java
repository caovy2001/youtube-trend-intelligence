package com.example.youtubetrend.keyword.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public record KeywordGenerationRequest(
    @NotEmpty @Size(max = 10) List<@NotBlank @Size(max = 120) String> seedKeywords,
    @Min(1) @Max(50) Integer maxResults
) {
    public int resultLimit() { return maxResults == null ? 20 : maxResults; }
}
