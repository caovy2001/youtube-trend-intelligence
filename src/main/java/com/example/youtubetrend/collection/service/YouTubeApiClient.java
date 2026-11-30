package com.example.youtubetrend.collection.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.*;

@Component
public class YouTubeApiClient {
    private final RestClient client;
    private final YouTubeApiProperties properties;

    public YouTubeApiClient(RestClient.Builder builder, YouTubeApiProperties properties) {
        this.client = builder.baseUrl(properties.getBaseUrl()).build();
        this.properties = properties;
    }

    public List<String> searchVideoIds(String keyword, String regionCode, String language) {
        JsonNode response = client.get().uri(uri -> uri.path("/search")
                .queryParam("part", "snippet").queryParam("type", "video")
                .queryParam("q", keyword).queryParam("maxResults", properties.getMaxResultsPerKeyword())
                .queryParam("order", "date").queryParam("regionCode", regionCode)
                .queryParam("relevanceLanguage", language).queryParam("key", properties.getApiKey()).build())
                .retrieve().body(JsonNode.class);
        if (response == null || !response.path("items").isArray()) return List.of();
        List<String> ids = new ArrayList<>();
        for (JsonNode item : response.path("items")) {
            String id = item.path("id").path("videoId").asText("");
            if (!id.isBlank()) ids.add(id);
        }
        return ids;
    }

    public JsonNode getVideos(List<String> ids) {
        if (ids.isEmpty()) return null;
        return client.get().uri(uri -> uri.path("/videos").queryParam("part", "snippet,statistics,contentDetails")
                .queryParam("id", String.join(",", ids)).queryParam("key", properties.getApiKey()).build())
                .retrieve().body(JsonNode.class);
    }
}
