package com.example.youtubetrend.media.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="video_packaging",uniqueConstraints=@UniqueConstraint(name="uq_video_packaging_version",columnNames={"asset_plan_id","metadata_version"}))
public class VideoPackaging {
    @Id private UUID id;
    @Column(name="asset_plan_id",nullable=false) private UUID assetPlanId;
    @Column(name="metadata_version",nullable=false) private int version;
    @Column(nullable=false,length=100) private String title;
    @Column(nullable=false,columnDefinition="text") private String description;
    @Column(name="tags_json",nullable=false,columnDefinition="text") private String tagsJson;
    @Column(name="hashtags_json",nullable=false,columnDefinition="text") private String hashtagsJson;
    @Column(name="pinned_comment",columnDefinition="text") private String pinnedComment;
    @Column(name="thumbnail_media_id") private UUID thumbnailMediaId;
    @Column(nullable=false,length=40) private String provider;
    @Column(name="provider_model",nullable=false,length=120) private String providerModel;
    @Column(name="review_status",nullable=false,length=20) private String reviewStatus;
    @Column(name="review_note",columnDefinition="text") private String reviewNote;
    @Column(name="reviewed_at") private OffsetDateTime reviewedAt;
    @Column(name="created_at",nullable=false) private OffsetDateTime createdAt;
    protected VideoPackaging(){}
    public VideoPackaging(UUID planId,int version,String title,String description,String tagsJson,String hashtagsJson,
        String pinnedComment,String provider,String model){
        id=UUID.randomUUID();assetPlanId=planId;this.version=version;this.title=title;this.description=description;
        this.tagsJson=tagsJson;this.hashtagsJson=hashtagsJson;this.pinnedComment=pinnedComment;
        this.provider=provider;providerModel=model;reviewStatus="PENDING";createdAt=OffsetDateTime.now();
    }
    public UUID getId(){return id;} public UUID getAssetPlanId(){return assetPlanId;} public int getVersion(){return version;}
    public String getTitle(){return title;} public String getDescription(){return description;}
    public String getTagsJson(){return tagsJson;} public String getHashtagsJson(){return hashtagsJson;}
    public String getPinnedComment(){return pinnedComment;} public UUID getThumbnailMediaId(){return thumbnailMediaId;}
    public String getProvider(){return provider;} public String getProviderModel(){return providerModel;}
    public String getReviewStatus(){return reviewStatus;} public String getReviewNote(){return reviewNote;}
    public OffsetDateTime getReviewedAt(){return reviewedAt;} public OffsetDateTime getCreatedAt(){return createdAt;}
    public void setThumbnailMediaId(UUID id){thumbnailMediaId=id;}
    public void review(String status,String note){
        if(!"PENDING".equals(reviewStatus))throw new IllegalArgumentException("Video metadata has already been reviewed");
        if(!"APPROVED".equals(status)&&!"REJECTED".equals(status))throw new IllegalArgumentException("Review status must be APPROVED or REJECTED");
        reviewStatus=status;reviewNote=note;reviewedAt=OffsetDateTime.now();
    }
}
