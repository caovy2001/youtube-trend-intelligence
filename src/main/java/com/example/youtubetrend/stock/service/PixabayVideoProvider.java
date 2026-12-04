package com.example.youtubetrend.stock.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pixabay Video API adapter. Successful responses are persisted and cached for
 * 24 hours to comply with Pixabay's API guidelines and avoid unnecessary quota use.
 */
@Component
public class PixabayVideoProvider implements StockVideoProvider {
    private static final Duration CACHE_TTL = Duration.ofHours(24);
    private static final Map<String, CacheEntry> MEMORY_CACHE = new ConcurrentHashMap<>();
    private static final TypeReference<List<StockVideoCandidate>> CANDIDATE_LIST = new TypeReference<>() {};
    private final String apiKey;
    private final RestClient client;
    private final ObjectMapper mapper;
    private final Path cacheDirectory;

    @Autowired
    public PixabayVideoProvider(
        @Value("${app.stock.pixabay.base-url:https://pixabay.com/api}") String baseUrl,
        @Value("${app.stock.pixabay.api-key:}") String apiKey,
        ObjectMapper mapper,
        @Value("${app.stock.cache-directory:./data/stock-cache}") String cacheDirectory) {
        this(apiKey, RestClient.builder().baseUrl(baseUrl).build(), mapper, Path.of(cacheDirectory));
    }

    public PixabayVideoProvider(String apiKey, RestClient client) {
        this(apiKey, client, new ObjectMapper(), Path.of("./build/pixabay-test-cache"));
    }

    public PixabayVideoProvider(String apiKey, RestClient client, ObjectMapper mapper, Path cacheDirectory) {
        this.apiKey = apiKey;
        this.client = client;
        this.mapper = mapper;
        this.cacheDirectory = cacheDirectory.toAbsolutePath().normalize();
    }

    @Override
    public List<StockVideoCandidate> search(String query, String orientation, String size, int page, int perPage) {
        requireKey();
        String cacheKey = cacheKey(String.join("|", "search", query, orientation, size,
            Integer.toString(page), Integer.toString(perPage)));
        List<StockVideoCandidate> cached = readCache(cacheKey);
        if (cached != null) return cached;

        JsonNode root = request(uri -> uri.path("/videos/")
            .queryParam("key", apiKey)
            .queryParam("q", query)
            .queryParam("page", page)
            .queryParam("per_page", perPage)
            .queryParam("safesearch", "true")
            .build());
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
        return writeCache(cacheKey, result);
    }

    @Override
    public StockVideoCandidate getVideo(long videoId) {
        requireKey();
        if (videoId <= 0) throw new IllegalArgumentException("Pixabay video ID must be positive");
        String cacheKey = cacheKey("video|" + videoId);
        List<StockVideoCandidate> cached = readCache(cacheKey);
        if (cached != null && !cached.isEmpty()) return cached.get(0);

        JsonNode root = request(uri -> uri.path("/videos/")
            .queryParam("key", apiKey)
            .queryParam("id", videoId)
            .queryParam("safesearch", "true")
            .build());
        JsonNode hits = root == null ? null : root.path("hits");
        if (hits == null || !hits.isArray() || hits.isEmpty()) {
            throw new IllegalArgumentException("Pixabay did not return the requested video");
        }
        StockVideoCandidate candidate = map(hits.get(0));
        if (candidate.id() != videoId) {
            throw new IllegalStateException("Pixabay returned a different video than requested");
        }
        writeCache(cacheKey, List.of(candidate));
        return candidate;
    }

    @Override
    public String providerName() {
        return "PIXABAY";
    }

    private JsonNode request(java.util.function.Function<org.springframework.web.util.UriBuilder, java.net.URI> uri) {
        try {
            String body = client.get().uri(uri).retrieve().body(String.class);
            if (body == null || body.isBlank()) return mapper.createObjectNode();
            try {
                return mapper.readTree(body);
            } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
                throw new IllegalStateException("Pixabay API returned invalid JSON.");
            }
        } catch (RestClientResponseException ex) {
            // Do not expose the request URL: Pixabay API keys are query parameters.
            if (ex.getStatusCode().value() == 429) {
                throw new IllegalStateException("Pixabay API rate limit reached (HTTP 429). Wait before searching again.");
            }
            throw new IllegalStateException("Pixabay API request failed with HTTP " + ex.getStatusCode().value() + ".");
        } catch (RestClientException ex) {
            // Do not expose the request URL: Pixabay API keys are query parameters.
            throw new IllegalStateException("Could not connect to Pixabay API. Check service availability.");
        }
    }

    private List<StockVideoCandidate> readCache(String key) {
        CacheEntry memory = MEMORY_CACHE.get(key);
        if (memory != null && memory.createdAt().plus(CACHE_TTL).isAfter(Instant.now())) return memory.results();
        if (memory != null) MEMORY_CACHE.remove(key, memory);

        Path file = cacheFile(key);
        try {
            if (!Files.exists(file)) return null;
            Instant modified = Files.getLastModifiedTime(file).toInstant();
            if (modified.plus(CACHE_TTL).isBefore(Instant.now())) {
                Files.deleteIfExists(file);
                return null;
            }
            List<StockVideoCandidate> results = mapper.readValue(file.toFile(), CANDIDATE_LIST);
            List<StockVideoCandidate> immutable = List.copyOf(results);
            MEMORY_CACHE.put(key, new CacheEntry(immutable, modified));
            return immutable;
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read the required Pixabay 24-hour cache", ex);
        }
    }

    private List<StockVideoCandidate> writeCache(String key, List<StockVideoCandidate> results) {
        List<StockVideoCandidate> immutable = List.copyOf(results);
        Path file = cacheFile(key);
        Path temporary = file.resolveSibling(file.getFileName() + "." + java.util.UUID.randomUUID() + ".tmp");
        try {
            Files.createDirectories(cacheDirectory);
            mapper.writeValue(temporary.toFile(), immutable);
            try { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            MEMORY_CACHE.put(key, new CacheEntry(immutable, Instant.now()));
            return immutable;
        } catch (IOException ex) {
            throw new IllegalStateException("Could not persist the required Pixabay 24-hour cache", ex);
        } finally {
            try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
        }
    }

    private Path cacheFile(String key) {
        return cacheDirectory.resolve(key + ".json");
    }

    private String cacheKey(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(apiKey.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            digest.update(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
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
