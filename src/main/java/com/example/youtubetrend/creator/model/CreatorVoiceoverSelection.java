package com.example.youtubetrend.creator.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "creator_voiceover_selections")
public class CreatorVoiceoverSelection {
    @Id private UUID id;
    @Column(name = "video_project_id", nullable = false) private UUID videoProjectId;
    @Column(name = "creator_media_id", nullable = false) private UUID creatorMediaId;
    @Column(name = "selected_at", nullable = false) private OffsetDateTime selectedAt;
    @Column(name = "selection_source", nullable = false, length = 30) private String selectionSource;

    protected CreatorVoiceoverSelection() {}
    public CreatorVoiceoverSelection(UUID projectId, UUID mediaId) {
        id = UUID.randomUUID();
        videoProjectId = projectId;
        creatorMediaId = mediaId;
        selectedAt = OffsetDateTime.now();
        selectionSource = "CREATOR_UPLOAD";
    }
    public UUID getId() { return id; }
    public UUID getVideoProjectId() { return videoProjectId; }
    public UUID getCreatorMediaId() { return creatorMediaId; }
    public OffsetDateTime getSelectedAt() { return selectedAt; }
    public String getSelectionSource() { return selectionSource; }
}
