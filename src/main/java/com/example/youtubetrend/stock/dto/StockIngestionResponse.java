package com.example.youtubetrend.stock.dto;

import com.example.youtubetrend.stock.model.StockSelection;
import java.time.OffsetDateTime;
import java.util.UUID;

public record StockIngestionResponse(UUID id, String status, String storageKey, String contentType,
    long byteSize, String sha256, OffsetDateTime downloadedAt) {
    public static StockIngestionResponse from(StockSelection selection) {
        return new StockIngestionResponse(selection.getId(),
            selection.getStorageKey() == null ? "NOT_DOWNLOADED" : "DOWNLOADED",
            selection.getStorageKey(), selection.getStoredContentType(), selection.getByteSize(),
            selection.getSha256(), selection.getDownloadedAt());
    }
}
