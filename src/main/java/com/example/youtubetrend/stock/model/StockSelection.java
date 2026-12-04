package com.example.youtubetrend.stock.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "stock_selections", uniqueConstraints = @UniqueConstraint(
    name = "uq_stock_selection_provider_video", columnNames = {"asset_plan_id", "item_sequence", "provider_video_id", "provider_file_id"}))
public class StockSelection {
    @Id private UUID id;
    @Column(name="asset_plan_id", nullable=false) private UUID assetPlanId;
    @Column(name="item_sequence", nullable=false) private int itemSequence;
    @Column(nullable=false, length=30) private String provider;
    @Column(name="provider_video_id", nullable=false) private long providerVideoId;
    @Column(name="provider_file_id", nullable=false) private long providerFileId;
    @Column(name="source_url", nullable=false, length=1000) private String sourceUrl;
    @Column(name="preview_url", length=1000) private String previewUrl;
    @Column(name="creator_name", nullable=false, length=250) private String creatorName;
    @Column(name="creator_url", length=1000) private String creatorUrl;
    @Column(name="download_url", nullable=false, length=1500) private String downloadUrl;
    @Column(name="duration_seconds", nullable=false) private int durationSeconds;
    @Column(name="width", nullable=false) private int width;
    @Column(name="height", nullable=false) private int height;
    @Column(name="file_quality", length=30) private String quality;
    @Column(name="file_type", length=100) private String fileType;
    @Column(name="review_status", nullable=false, length=20) private String reviewStatus;
    @Column(name="review_note", columnDefinition="text") private String reviewNote;
    @Column(name="reviewed_at") private OffsetDateTime reviewedAt;
    @Column(name="created_at", nullable=false) private OffsetDateTime createdAt;
    @Column(name="storage_key", length=500) private String storageKey;
    @Column(name="stored_content_type", length=100) private String storedContentType;
    @Column(name="byte_size") private Long byteSize;
    @Column(name="sha256", length=64) private String sha256;
    @Column(name="downloaded_at") private OffsetDateTime downloadedAt;

    protected StockSelection() {}
    public StockSelection(UUID planId,int sequence,String provider,long videoId,long fileId,String sourceUrl,String previewUrl,
        String creatorName,String creatorUrl,String downloadUrl,int duration,int width,int height,String quality,String fileType) {
        id=UUID.randomUUID(); assetPlanId=planId; itemSequence=sequence;
        this.provider=provider == null || provider.isBlank() ? "PIXABAY" : provider;
        providerVideoId=videoId; providerFileId=fileId; this.sourceUrl=sourceUrl; this.previewUrl=previewUrl;
        this.creatorName=creatorName; this.creatorUrl=creatorUrl; this.downloadUrl=downloadUrl;
        durationSeconds=duration; this.width=width; this.height=height; this.quality=quality; this.fileType=fileType;
        reviewStatus="PENDING"; createdAt=OffsetDateTime.now();
    }
    public UUID getId(){return id;} public UUID getAssetPlanId(){return assetPlanId;}
    public int getItemSequence(){return itemSequence;} public String getProvider(){return provider;}
    public long getProviderVideoId(){return providerVideoId;} public long getProviderFileId(){return providerFileId;}
    public String getSourceUrl(){return sourceUrl;} public String getPreviewUrl(){return previewUrl;}
    public String getCreatorName(){return creatorName;} public String getCreatorUrl(){return creatorUrl;}
    public String getDownloadUrl(){return downloadUrl;} public int getDurationSeconds(){return durationSeconds;}
    public int getWidth(){return width;} public int getHeight(){return height;} public String getQuality(){return quality;}
    public String getFileType(){return fileType;} public String getReviewStatus(){return reviewStatus;}
    public String getReviewNote(){return reviewNote;} public OffsetDateTime getReviewedAt(){return reviewedAt;}
    public OffsetDateTime getCreatedAt(){return createdAt;}
    public String getStorageKey(){return storageKey;} public String getStoredContentType(){return storedContentType;}
    public Long getByteSize(){return byteSize;} public String getSha256(){return sha256;}
    public OffsetDateTime getDownloadedAt(){return downloadedAt;}
    public void review(String status,String note){
        if(!"PENDING".equals(reviewStatus)) throw new IllegalArgumentException("Stock selection has already been reviewed");
        if(!"APPROVED".equals(status)&&!"REJECTED".equals(status)) throw new IllegalArgumentException("Review status must be APPROVED or REJECTED");
        reviewStatus=status; reviewNote=note; reviewedAt=OffsetDateTime.now();
    }
    public void markDownloaded(String key,String contentType,long size,String checksum,OffsetDateTime at) {
        if (!"APPROVED".equals(reviewStatus)) throw new IllegalStateException("Only approved stock selections can be downloaded");
        if (storageKey != null) throw new IllegalStateException("Stock video has already been downloaded");
        storageKey=key; storedContentType=contentType; byteSize=size; sha256=checksum; downloadedAt=at;
    }
}
