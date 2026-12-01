package com.example.youtubetrend.stock.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.ArrayList;
import java.util.List;

@Component
public class PexelsVideoProvider implements StockVideoProvider {
    private final String apiKey;
    private final RestClient client;

    public PexelsVideoProvider(@Value("${app.stock.pexels.base-url:https://api.pexels.com/v1}") String baseUrl,
                               @Value("${app.stock.pexels.api-key:}") String apiKey) {
        this.apiKey = apiKey;
        this.client = RestClient.builder().baseUrl(baseUrl)
            .defaultHeader("Authorization", apiKey == null ? "" : apiKey).build();
    }

    @Override
    public List<StockVideoCandidate> search(String query, String orientation, String size, int page, int perPage) {
        requireKey();
        JsonNode root = client.get().uri(uri -> uri.path("/videos/search")
            .queryParam("query", query).queryParam("orientation", orientation)
            .queryParam("size", size).queryParam("page", page)
            .queryParam("per_page", perPage).build()).retrieve().body(JsonNode.class);
        List<StockVideoCandidate> result = new ArrayList<>();
        if (root != null && root.path("videos").isArray()) {
            root.path("videos").forEach(node -> result.add(map(node)));
        }
        return result;
    }

    @Override
    public StockVideoCandidate getVideo(long videoId) {
        requireKey();
        JsonNode node = client.get().uri("/videos/videos/{id}", videoId)
            .retrieve().body(JsonNode.class);
        if (node == null || node.path("id").asLong() != videoId) {
            throw new IllegalStateException("Pexels did not return the requested video");
        }
        return map(node);
    }

    private void requireKey() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("PEXELS_API_KEY is required for stock video search");
        }
    }

    private StockVideoCandidate map(JsonNode node) {
        JsonNode user = node.path("user");
        List<StockVideoFile> files = new ArrayList<>();
        if (node.path("video_files").isArray()) {
            node.path("video_files").forEach(file -> files.add(new StockVideoFile(
                file.path("id").asLong(), file.path("quality").asText("unknown"),
                file.path("file_type").asText("video/mp4"), file.path("width").asInt(),
                file.path("height").asInt(), file.path("link").asText())));
        }
        return new StockVideoCandidate(node.path("id").asLong(), node.path("url").asText(),
            node.path("image").asText(), node.path("duration").asInt(),
            node.path("width").asInt(), node.path("height").asInt(),
            user.path("name").asText("Unknown creator"), user.path("url").asText(), files);
    }
}