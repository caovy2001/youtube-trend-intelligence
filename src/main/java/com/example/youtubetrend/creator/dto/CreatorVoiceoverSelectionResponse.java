package com.example.youtubetrend.creator.dto;

import com.example.youtubetrend.creator.model.CreatorVoiceoverSelection;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CreatorVoiceoverSelectionResponse(UUID id, UUID creatorMediaId,
    OffsetDateTime selectedAt, String selectionSource) {
    public static CreatorVoiceoverSelectionResponse from(CreatorVoiceoverSelection selection) {
        return new CreatorVoiceoverSelectionResponse(selection.getId(), selection.getCreatorMediaId(),
            selection.getSelectedAt(), selection.getSelectionSource());
    }
}
