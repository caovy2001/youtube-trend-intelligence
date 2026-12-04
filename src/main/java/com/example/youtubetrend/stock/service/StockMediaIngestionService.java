package com.example.youtubetrend.stock.service;

import com.example.youtubetrend.stock.dto.StockIngestionResponse;
import com.example.youtubetrend.common.exception.ConflictException;
import com.example.youtubetrend.stock.model.StockSelection;
import com.example.youtubetrend.stock.repository.StockSelectionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class StockMediaIngestionService {
    private final StockSelectionRepository selections;
    private final StockDownloadProvider downloader;
    private final Path storageDirectory;
    private final long maxBytes;

    public StockMediaIngestionService(StockSelectionRepository selections, StockDownloadProvider downloader,
        @Value("${app.stock.storage-directory:./data/stock-media}") String storageDirectory,
        @Value("${app.stock.max-file-bytes:262144000}") long maxBytes) {
        this.selections = selections; this.downloader = downloader;
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
    }

    @Transactional
    public StockIngestionResponse download(UUID id) {
        StockSelection selection = selections.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Stock selection not found"));
        if (!"APPROVED".equals(selection.getReviewStatus()))
            throw new ConflictException("Only approved stock selections can be downloaded");
        if (selection.getStorageKey() != null) return StockIngestionResponse.from(selection);
        validateStockUrl(selection.getProvider(), selection.getDownloadUrl());
        Path target = storageDirectory.resolve("stock").resolve(id + ".mp4").normalize();
        if (!target.startsWith(storageDirectory)) throw new IllegalArgumentException("Invalid media storage path");
        Path temporary = target.resolveSibling(target.getFileName() + "." + UUID.randomUUID() + ".part");
        try {
            Files.createDirectories(target.getParent());
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long bytes = 0;
            String contentType;
            try (StockDownloadResponse response = downloader.download(selection.getProvider(), selection.getDownloadUrl())) {
                contentType = response.contentType().split(";", 2)[0].trim().toLowerCase();
                if (!"video/mp4".equals(contentType))
                    throw new IllegalArgumentException("Only video/mp4 stock files are supported");
                try (InputStream input = response.body(); OutputStream output = Files.newOutputStream(temporary)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        bytes += read;
                        if (bytes > maxBytes) throw new IllegalArgumentException("Stock video exceeds the configured size limit");
                        digest.update(buffer, 0, read);
                        output.write(buffer, 0, read);
                    }
                }
            }
            if (bytes == 0) throw new IllegalArgumentException("Downloaded stock video is empty");
            try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temporary, target); }
            String key = "stock/" + id + ".mp4";
            selection.markDownloaded(key, contentType, bytes, HexFormat.of().formatHex(digest.digest()), OffsetDateTime.now());
            return StockIngestionResponse.from(selection);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not download stock video", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Stock video download was interrupted", ex);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        } finally {
            try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
        }
    }

    private void validateStockUrl(String provider, String value) {
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            boolean trustedHost = "PIXABAY".equals(provider) ? "cdn.pixabay.com".equals(host)
                : "PEXELS".equals(provider) && ("videos.pexels.com".equals(host) || "images.pexels.com".equals(host));
            if (!"https".equalsIgnoreCase(uri.getScheme()) || !trustedHost
                || uri.getUserInfo() != null || uri.getPort() != -1)
                throw new IllegalArgumentException("Stock download URL must use a trusted HTTPS CDN for its provider");
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Invalid stock download URL", ex);
        }
    }
}
