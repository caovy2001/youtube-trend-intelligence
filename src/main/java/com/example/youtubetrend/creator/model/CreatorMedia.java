package com.example.youtubetrend.creator.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "creator_media", uniqueConstraints = @UniqueConstraint(
    name = "uq_creator_media_retry", columnNames = {"asset_plan_id", "item_sequence", "category", "sha256"}))
public class CreatorMedia {
    @Id private UUID id;
    @Column(name = "asset_plan_id", nullable = false) private UUID assetPlanId;
    @Column(name = "item_sequence", nullable = false) private int itemSequence;
    @Column(nullable = false, length = 30) private String category;
    @Column(name = "original_filename", nullable = false, length = 255) private String originalFilename;
    @Column(name = "mime_type", nullable = false, length = 100) private String mimeType;
    @Column(name = "byte_size", nullable = false) private long byteSize;
    @Column(nullable = false, length = 64) private String sha256;
    @Column(name = "storage_key", nullable = false, unique = true, length = 500) private String storageKey;
    @Column(name = "review_status", nullable = false, length = 20) private String reviewStatus = "PENDING";
    @Column(name = "review_note", columnDefinition = "text") private String reviewNote;
    @Column(name = "reviewed_at") private OffsetDateTime reviewedAt;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;

    protected CreatorMedia() {}

    public CreatorMedia(UUID planId, int sequence, String category, String filename, String mimeType,
                        long byteSize, String sha256, String storageKey) {
        this.id = UUID.randomUUID();
        this.assetPlanId = planId;
        this.itemSequence = sequence;
        this.category = category;
        this.originalFilename = filename;
        this.mimeType = mimeType;
        this.byteSize = byteSize;
        this.sha256 = sha256;
        this.storageKey = storageKey;
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public UUID getAssetPlanId() { return assetPlanId; }
    public int getItemSequence() { return itemSequence; }
    public String getCategory() { return category; }
    public String getOriginalFilename() { return originalFilename; }
    public String getMimeType() { return mimeType; }
    public long getByteSize() { return byteSize; }
    public String getSha256() { return sha256; }
    public String getStorageKey() { return storageKey; }
    public String getReviewStatus() { return reviewStatus; }
    public String getReviewNote() { return reviewNote; }
    public OffsetDateTime getReviewedAt() { return reviewedAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }

    public void review(String status, String note) {
        if (!"PENDING".equals(reviewStatus)) throw new IllegalArgumentException("Creator media has already been reviewed");
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status))
            throw new IllegalArgumentException("Review status must be APPROVED or REJECTED");
        reviewStatus = status;
        reviewNote = note;
        reviewedAt = OffsetDateTime.now();
    }
}
