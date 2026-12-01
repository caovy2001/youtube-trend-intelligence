package com.example.youtubetrend.assets.model;

import com.example.youtubetrend.channel.model.VideoFormat;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "asset_plans", uniqueConstraints = @UniqueConstraint(
    name = "uq_asset_plan_script_version", columnNames = {"script_id", "plan_version"}
))
public class AssetPlan {
    @Id private UUID id;
    @Column(name = "script_id", nullable = false) private UUID scriptId;
    @Column(name = "channel_id", nullable = false) private UUID channelId;
    @Column(name = "opportunity_id", nullable = false) private UUID opportunityId;
    @Column(name = "collected_video_id", nullable = false) private UUID collectedVideoId;
    @Column(name = "plan_version", nullable = false) private int version;
    @Enumerated(EnumType.STRING) @Column(name = "video_format", nullable = false, length = 30) private VideoFormat format;
    @Column(name = "aspect_ratio", nullable = false, length = 10) private String aspectRatio;
    @Column(name = "assets_json", nullable = false, columnDefinition = "text") private String assetsJson;
    @Column(name = "research_notes_json", nullable = false, columnDefinition = "text") private String researchNotesJson;
    @Column(nullable = false, length = 20) private String status;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;

    protected AssetPlan() {}

    public AssetPlan(UUID scriptId, UUID channelId, UUID opportunityId, UUID collectedVideoId,
                     int version, VideoFormat format, String aspectRatio, String assetsJson,
                     String researchNotesJson) {
        this.id = UUID.randomUUID();
        this.scriptId = scriptId;
        this.channelId = channelId;
        this.opportunityId = opportunityId;
        this.collectedVideoId = collectedVideoId;
        this.version = version;
        this.format = format;
        this.aspectRatio = aspectRatio;
        this.assetsJson = assetsJson;
        this.researchNotesJson = researchNotesJson;
        this.status = "DRAFT";
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public UUID getScriptId() { return scriptId; }
    public UUID getChannelId() { return channelId; }
    public UUID getOpportunityId() { return opportunityId; }
    public UUID getCollectedVideoId() { return collectedVideoId; }
    public int getVersion() { return version; }
    public VideoFormat getFormat() { return format; }
    public String getAspectRatio() { return aspectRatio; }
    public String getAssetsJson() { return assetsJson; }
    public String getResearchNotesJson() { return researchNotesJson; }
    public String getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}