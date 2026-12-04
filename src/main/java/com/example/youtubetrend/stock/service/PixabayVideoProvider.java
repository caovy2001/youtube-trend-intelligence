package com.example.youtubetrend.stock.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pixabay Video API adapter. Search responses are cached in memory for 24 hours
 * to comply with Pixabay's API guidelines and to avoid unnecessary quota use.
 */
@Component
public class PixabayVideoProvider implements StockVideoProvider {
    private static final Duration CACHE_TTL = Duration.ofHours(24);
    private static final Map<String, CacheEntry> CACHE = new ConcurrentHashMap<>();
    private final String apiKey;
    private final RestClient client;

    public PixabayVideoProvider(
        @Value("${app.stock.pixabay.base-url:https://pixabay.com/api}") String baseUrl,
        @Value("${app.stock.pixabay.api-key:}") String apiKey) {
        this(apiKey, RestClient.builder().baseUrl(baseUrl).build());
    }

    PixabayVideoProvider(String apiKey, RestClient client) {
        this.apiKey = apiKey;
        this.client = client;
    }

    @Override
    public List<StockVideoCandidate> search(String query, String orientation, String size, int page, int perPage) {
        requireKey();
        String cacheKey = String.join("|", "search", query, orientation, size,
            Integer.toString(page), Integer.toString(perPage));
        List<StockVideoCandidate> cached = cached(cacheKey);
        if (cached != null) return cached;

        JsonNode root = client.get().uri(uri -> uri.path("/videos/")
            .queryParam("key", apiKey)
            .queryParam("q", query)
            .queryParam("page", page)
            .queryParam("per_page", perPage)
            .queryParam("safesearch", "true")
            .build()).retrieve().body(JsonNode.class);

        List<StockVideoCandidate> result = new ArrayList<>();
        if (root != null && root.path("hits").isArray()) {
            root.path("hits").forEach(hit -> {
                StockVideoCandidate candidate = map(hit);
                if (matchesOrientation(candidate, orientation)) {
                    List<StockVideoFile> matchingFiles = candidate.files().stream()
                        .filter(file -> matchesSize(file, size)).toList();
                    if (!matchingFiles.isEmpty()) {
                        result.add(new StockVideoCandidate(candidate.id(), candidate.pageUrl(),
                            candidate.previewUrl(), candidate.durationSeconds(), candidate.width(),
                            candidate.height(), candidate.creatorName(), candidate.creatorUrl(), matchingFiles));
                    }
                }
            });
        }
        List<StockVideoCandidate> immutable = List.copyOf(result);
        CACHE.put(cacheKey, new CacheEntry(immutable, Instant.now()));
        return immutable;
    }

    @Override
    public StockVideoCandidate getVideo(long videoId) {
        requireKey();
        if (videoId <= 0) throw new IllegalArgumentException("Pixabay video ID must be positive");
        String cacheKey = "video|" + videoId;
        List<StockVideoCandidate> cached = cached(cacheKey);
        if (cached != null && !cached.isEmpty()) return cached.get(0);

        JsonNode root = client.get().uri(uri -> uri.path("/videos/")
            .queryParam("key", apiKey)
            .queryParam("id", videoId)
            .queryParam("safesearch", "true")
            .build()).retrieve().body(JsonNode.class);
        JsonNode hits = root == null ? null : root.path("hits");
        if (hits == null || !hits.isArray() || hits.isEmpty()) {
            throw new IllegalArgumentException("Pixabay did not return the requested video");
        }
        StockVideoCandidate candidate = map(hits.get(0));
        if (candidate.id() != videoId) {
            throw new IllegalStateException("Pixabay returned a different video than requested");
        }
        CACHE.put(cacheKey, new CacheEntry(List.of(candidate), Instant.now()));
        return candidate;
    }

    @Override
    public String providerName() {
        return "PIXABAY";
    }

    private List<StockVideoCandidate> cached(String key) {
        CacheEntry entry = CACHE.get(key);
        if (entry == null) return null;
        if (entry.createdAt().plus(CACHE_TTL).isBefore(Instant.now())) {
            CACHE.remove(key, entry);
            return null;
        }
        return entry.results();
    }

    private void requireKey() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("PIXABAY_API_KEY is required for stock video search");
        }
    }

    private StockVideoCandidate map(JsonNode hit) {
        long videoId = hit.path("id").asLong();
        JsonNode videos = hit.path("videos");
        List<StockVideoFile> files = new ArrayList<>();
        addFile(files, videoId, videos.path("tiny"), 1, "tiny");
        addFile(files, videoId, videos.path("small"), 2, "small");
        addFile(files, videoId, videos.path("medium"), 3, "medium");
        addFile(files, videoId, videos.path("large"), 4, "large");

        StockVideoFile best = files.stream()
            .max(Comparator.comparingLong(file -> (long) file.width() * file.height()))
            .orElse(null);
        int width = best == null ? 0 : best.width();
        int height = best == null ? 0 : best.height();
        String preview = firstText(videos.path("medium").path("thumbnail"),
            videos.path("small").path("thumbnail"), hit.path("userImageURL"));
        String creator = hit.path("user").asText("Unknown creator");
        long userId = hit.path("user_id").asLong();
        String creatorUrl = userId > 0
            ? "https://pixabay.com/users/" + creator + "-" + userId + "/"
            : "https://pixabay.com/";
        return new StockVideoCandidate(videoId, hit.path("pageURL").asText(),
            preview, hit.path("duration").asInt(), width, height, creator, creatorUrl, files);
    }

    private void addFile(List<StockVideoFile> files, long videoId, JsonNode variant, int variantCode, String quality) {
        String url = variant.path("url").asText();
        if (url.isBlank()) return;
        long fileId = Math.addExact(Math.multiplyExact(videoId, 10L), variantCode);
        files.add(new StockVideoFile(fileId, quality, "video/mp4",
            variant.path("width").asInt(), variant.path("height").asInt(), url));
    }

    private boolean matchesOrientation(StockVideoCandidate candidate, String orientation) {
        return switch (orientation) {
            case "landscape" -> candidate.width() >= candidate.height();
            case "portrait" -> candidate.height() > candidate.width();
            case "square" -> candidate.width() == candidate.height();
            default -> false;
        };
    }

    private boolean matchesSize(StockVideoFile file, String size) {
        int longestSide = Math.max(file.width(), file.height());
        return switch (size) {
            case "large" -> longestSide >= 1920;
            case "medium" -> longestSide >= 1280;
            case "small" -> longestSide >= 640;
            default -> false;
        };
    }

    private String firstText(JsonNode... nodes) {
        for (JsonNode node : nodes) {
            String value = node.asText();
            if (value != null && !value.isBlank()) return value;
        }
        return "";
    }

    private record CacheEntry(List<StockVideoCandidate> results, Instant createdAt) {}
}
