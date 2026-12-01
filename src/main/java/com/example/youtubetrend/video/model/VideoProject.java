package com.example.youtubetrend.video.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="video_projects", uniqueConstraints=@UniqueConstraint(name="uq_video_project_asset_plan",columnNames="asset_plan_id"))
public class VideoProject {
    @Id private UUID id;
    @Column(name="asset_plan_id",nullable=false,unique=true) private UUID assetPlanId;
    @Column(name="voiceover_key",length=500) private String voiceoverKey;
    @Column(name="output_key",length=500) private String outputKey;
    @Column(name="duration_seconds") private Integer durationSeconds;
    @Column(nullable=false,length=20) private String status;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    @Column(name="rendered_at") private OffsetDateTime renderedAt;
    protected VideoProject(){}
    public VideoProject(UUID planId){id=UUID.randomUUID();assetPlanId=planId;status="DRAFT";createdAt=OffsetDateTime.now();}
    public UUID getId(){return id;} public UUID getAssetPlanId(){return assetPlanId;}
    public String getVoiceoverKey(){return voiceoverKey;} public String getOutputKey(){return outputKey;}
    public Integer getDurationSeconds(){return durationSeconds;} public String getStatus(){return status;}
    public OffsetDateTime getCreatedAt(){return createdAt;} public OffsetDateTime getRenderedAt(){return renderedAt;}
    public void setVoiceoverKey(String key){voiceoverKey=key;status="DRAFT";outputKey=null;renderedAt=null;}
    public void markRendered(String key,int duration){outputKey=key;durationSeconds=duration;status="RENDERED";renderedAt=OffsetDateTime.now();}
}
