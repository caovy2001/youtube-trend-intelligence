package com.example.youtubetrend.publishing.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="youtube_feedback_reports", uniqueConstraints=@UniqueConstraint(
    name="uq_youtube_feedback_project_version", columnNames={"video_project_id","report_version"}))
public class YouTubeFeedbackReport {
    @Id private UUID id;
    @Column(name="video_project_id",nullable=false) private UUID videoProjectId;
    @Column(name="report_version",nullable=false) private int version;
    @Column(name="report_status",nullable=false,length=30) private String status;
    @Column(name="comparison_start",nullable=false) private LocalDate comparisonStart;
    @Column(name="comparison_end",nullable=false) private LocalDate comparisonEnd;
    @Column(name="metrics_json",nullable=false,columnDefinition="text") private String metricsJson;
    @Column(name="insights_json",nullable=false,columnDefinition="text") private String insightsJson;
    @Column(name="recommendations_json",nullable=false,columnDefinition="text") private String recommendationsJson;
    @Column(name="context_json",nullable=false,columnDefinition="text") private String contextJson;
    @Column(name="generated_at",nullable=false) private OffsetDateTime generatedAt;

    protected YouTubeFeedbackReport() {}
    public YouTubeFeedbackReport(UUID projectId,int version,String status,LocalDate start,LocalDate end,
        String metricsJson,String insightsJson,String recommendationsJson,String contextJson) {
        id=UUID.randomUUID();videoProjectId=projectId;this.version=version;this.status=status;
        comparisonStart=start;comparisonEnd=end;this.metricsJson=metricsJson;this.insightsJson=insightsJson;
        this.recommendationsJson=recommendationsJson;this.contextJson=contextJson;generatedAt=OffsetDateTime.now();
    }
    public UUID getId(){return id;} public UUID getVideoProjectId(){return videoProjectId;}
    public int getVersion(){return version;} public String getStatus(){return status;}
    public LocalDate getComparisonStart(){return comparisonStart;} public LocalDate getComparisonEnd(){return comparisonEnd;}
    public String getMetricsJson(){return metricsJson;} public String getInsightsJson(){return insightsJson;}
    public String getRecommendationsJson(){return recommendationsJson;} public String getContextJson(){return contextJson;}
    public OffsetDateTime getGeneratedAt(){return generatedAt;}
}
