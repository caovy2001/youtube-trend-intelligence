package com.example.youtubetrend.publishing.dto;

import com.example.youtubetrend.publishing.model.YouTubeFeedbackReport;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record YouTubeFeedbackResponse(UUID id,UUID videoProjectId,int reportVersion,String status,
    LocalDate comparisonStart,LocalDate comparisonEnd,JsonNode metrics,JsonNode insights,
    JsonNode recommendations,JsonNode context,OffsetDateTime generatedAt) {
    public static YouTubeFeedbackResponse from(YouTubeFeedbackReport report,JsonNode metrics,
        JsonNode insights,JsonNode recommendations,JsonNode context) {
        return new YouTubeFeedbackResponse(report.getId(),report.getVideoProjectId(),report.getVersion(),
            report.getStatus(),report.getComparisonStart(),report.getComparisonEnd(),metrics,insights,
            recommendations,context,report.getGeneratedAt());
    }
}
