package com.example.youtubetrend.publishing.dto;

import com.example.youtubetrend.publishing.model.YouTubeFeedbackReport;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record YouTubeFeedbackResponse(UUID id,UUID videoProjectId,int reportVersion,String status,
    LocalDate comparisonStart,LocalDate comparisonEnd,Object metrics,Object insights,
    Object recommendations,Object context,OffsetDateTime generatedAt) {
    public static YouTubeFeedbackResponse from(YouTubeFeedbackReport report,Object metrics,
        Object insights,Object recommendations,Object context) {
        return new YouTubeFeedbackResponse(report.getId(),report.getVideoProjectId(),report.getVersion(),
            report.getStatus(),report.getComparisonStart(),report.getComparisonEnd(),metrics,insights,
            recommendations,context,report.getGeneratedAt());
    }
}
