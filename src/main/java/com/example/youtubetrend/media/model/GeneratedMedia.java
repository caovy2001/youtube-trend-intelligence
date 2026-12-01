package com.example.youtubetrend.media.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "generated_media")
public class GeneratedMedia {
    @Id private UUID id;
    @Column(name = "asset_plan_id", nullable = false) private UUID assetPlanId;
    @Column(name = "item_sequence", nullable = false) private int itemSequence;
    @Column(name = "generation_version", nullable = false) private int version;
    @Column(name = "source_prompt", nullable = false, columnDefinition = "text") private String prompt;
    @Column(name = "storage_key", nullable = false, unique = true, length = 500) private String storageKey;
    @Column(name = "mime_type", nullable = false, length = 100) private String mimeType;
    @Column(name = "byte_size", nullable = false) private long byteSize;
    @Column(nullable = false, length = 40) private String provider;
    @Column(name = "provider_model", nullable = false, length = 120) private String model;
    @Column(nullable = false, length = 30) private String quality;
    @Column(name = "image_size", nullable = false, length = 30) private String imageSize;
    @Column(name = "media_type", nullable = false, length = 30) private String mediaType = "ASSET";
    @Column(name = "review_status", nullable = false, length = 20) private String reviewStatus;
    @Column(name = "review_note", columnDefinition = "text") private String reviewNote;
    @Column(name = "reviewed_at") private OffsetDateTime reviewedAt;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;

    protected GeneratedMedia() {}

    public GeneratedMedia(UUID planId, int sequence, int version, String prompt, String storageKey,
                          String mimeType, long byteSize, String provider, String model,
                          String quality, String imageSize) {
        this.id = UUID.randomUUID();
        this.assetPlanId = planId;
        this.itemSequence = sequence;
        this.version = version;
        this.prompt = prompt;
        this.storageKey = storageKey;
        this.mimeType = mimeType;
        this.byteSize = byteSize;
        this.provider = provider;
        this.model = model;
        this.quality = quality;
        this.imageSize = imageSize;
        this.mediaType = "ASSET";
        this.reviewStatus = "PENDING";
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public UUID getAssetPlanId() { return assetPlanId; }
    public int getItemSequence() { return itemSequence; }
    public int getVersion() { return version; }
    public String getPrompt() { return prompt; }
    public String getStorageKey() { return storageKey; }
    public String getMimeType() { return mimeType; }
    public long getByteSize() { return byteSize; }
    public String getProvider() { return provider; }
    public String getModel() { return model; }
    public String getQuality() { return quality; }
    public String getImageSize() { return imageSize; }
    public String getMediaType() { return mediaType; }
    public String getReviewStatus() { return reviewStatus; }
    public String getReviewNote() { return reviewNote; }
    public OffsetDateTime getReviewedAt() { return reviewedAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }

    public void setMediaType(String mediaType) { this.mediaType = mediaType; }

    public void review(String status, String note) {
        if (!"PENDING".equals(reviewStatus)) throw new IllegalArgumentException("Generated media has already been reviewed");
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) throw new IllegalArgumentException("Review status must be APPROVED or REJECTED");
        this.reviewStatus = status;
        this.reviewNote = note;
        this.reviewedAt = OffsetDateTime.now();
    }
}