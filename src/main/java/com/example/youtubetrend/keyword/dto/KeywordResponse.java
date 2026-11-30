package com.example.youtubetrend.keyword.dto;

import com.example.youtubetrend.keyword.model.*;
import java.time.OffsetDateTime;
import java.util.UUID;

public record KeywordResponse(UUID id, UUID channelId, String text, KeywordType type,
                              KeywordSource source, KeywordStatus status, OffsetDateTime createdAt) {
    public static KeywordResponse from(Keyword k) {
        return new KeywordResponse(k.getId(), k.getChannelId(), k.getText(), k.getType(),
            k.getSource(), k.getStatus(), k.getCreatedAt());
    }
}
