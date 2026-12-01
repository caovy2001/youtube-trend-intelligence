package com.example.youtubetrend.script.model;

import com.example.youtubetrend.channel.model.VideoFormat;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "video_scripts", uniqueConstraints = @UniqueConstraint(
    name = "uq_script_opportunity_format_version",
    columnNames = {"opportunity_id", "video_format", "script_version"}
))
public class VideoScript {
    @Id private UUID id;
    @Column(name = "opportunity_id", nullable = false) private UUID opportunityId;
    @Column(name = "channel_id", nullable = false) private UUID channelId;
    @Column(name = "analysis_id", nullable = false) private UUID analysisId;
    @Column(name = "collected_video_id", nullable = false) private UUID collectedVideoId;
    @Enumerated(EnumType.STRING) @Column(name = "video_format", nullable = false, length = 30) private VideoFormat format;
    @Column(name = "script_version", nullable = false) private int version;
    @Column(name = "target_duration_seconds", nullable = false) private int targetDurationSeconds;
    @Column(nullable = false, length = 300) private String title;
    @Column(nullable = false, length = 2000) private String hook;
    @Column(name = "sections_json", nullable = false, columnDefinition = "text") private String sectionsJson;
    @Column(name = "closing_text", nullable = false, columnDefinition = "text") private String closing;
    @Column(name = "research_notes_json", nullable = false, columnDefinition = "text") private String researchNotesJson;
    @Column(nullable = false, length = 40) private String provider;
    @Column(name = "provider_model", nullable = false, length = 120) private String providerModel;
    @Column(nullable = false, length = 20) private String status;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;

    protected VideoScript() {}

    public VideoScript(UUID opportunityId, UUID channelId, UUID analysisId, UUID collectedVideoId,
                       VideoFormat format, int version, int targetDurationSeconds, String title,
                       String hook, String sectionsJson, String closing, String researchNotesJson,
                       String provider, String providerModel) {
        this.id = UUID.randomUUID();
        this.opportunityId = opportunityId;
        this.channelId = channelId;
        this.analysisId = analysisId;
        this.collectedVideoId = collectedVideoId;
        this.format = format;
        this.version = version;
        this.targetDurationSeconds = targetDurationSeconds;
        this.title = title;
        this.hook = hook;
        this.sectionsJson = sectionsJson;
        this.closing = closing;
        this.researchNotesJson = researchNotesJson;
        this.provider = provider;
        this.providerModel = providerModel;
        this.status = "DRAFT";
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public UUID getOpportunityId() { return opportunityId; }
    public UUID getChannelId() { return channelId; }
    public UUID getAnalysisId() { return analysisId; }
    public UUID getCollectedVideoId() { return collectedVideoId; }
    public VideoFormat getFormat() { return format; }
    public int getVersion() { return version; }
    public int getTargetDurationSeconds() { return targetDurationSeconds; }
    public String getTitle() { return title; }
    public String getHook() { return hook; }
    public String getSectionsJson() { return sectionsJson; }
    public String getClosing() { return closing; }
    public String getResearchNotesJson() { return researchNotesJson; }
    public String getProvider() { return provider; }
    public String getProviderModel() { return providerModel; }
    public String getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}