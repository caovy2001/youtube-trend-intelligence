package com.example.youtubetrend.collection.dto;

import com.example.youtubetrend.collection.model.CollectionRun;
import com.example.youtubetrend.collection.model.CollectionStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CollectionRunResponse(UUID id, UUID channelId, CollectionStatus status,
        int roundsExecuted, int keywordsSearched, int videosFound, int videosQualified,
        String failureReason, OffsetDateTime startedAt, OffsetDateTime completedAt) {
    public static CollectionRunResponse from(CollectionRun run) {
        return new CollectionRunResponse(run.getId(), run.getChannelId(), run.getStatus(),
                run.getRoundsExecuted(), run.getKeywordsSearched(), run.getVideosFound(),
                run.getVideosQualified(), run.getFailureReason(), run.getStartedAt(), run.getCompletedAt());
    }
}
