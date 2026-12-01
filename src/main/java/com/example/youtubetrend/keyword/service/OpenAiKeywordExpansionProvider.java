package com.example.youtubetrend.keyword.service;

import com.example.youtubetrend.channel.dto.ChannelResponse;
import com.example.youtubetrend.common.exception.ManualAiSupport;
import com.example.youtubetrend.keyword.model.KeywordType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "app.keyword.provider", havingValue = "openai", matchIfMissing = true)
public class OpenAiKeywordExpansionProvider implements KeywordExpansionProvider {
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String model;
    private final String apiKey;

    public OpenAiKeywordExpansionProvider(
        @Value("${app.keyword.openai.base-url}") String baseUrl,
        @Value("${app.keyword.openai.api-key}") String apiKey,
        @Value("${app.keyword.openai.model}") String model,
        ObjectMapper mapper
    ) {
        this.apiKey = apiKey;
        this.client = RestClient.builder().baseUrl(baseUrl)
            .defaultHeader("Authorization", "Bearer " + (apiKey == null ? "" : apiKey)).build();
        this.mapper = mapper;
        this.model = model;
    }

    @Override
    public List<KeywordSuggestion> expand(ChannelResponse channel, List<String> seeds, int limit) {
        String prompt = "Generate up to " + limit + " YouTube research keywords. "
            + "Niche: " + channel.niche() + ". Language: " + channel.targetLanguage()
            + ". Market: " + channel.targetMarket() + ". Pillars: " + channel.contentPillars()
            + ". Seed keywords: " + seeds + ". Return ONLY JSON: "
            + "{\"keywords\":[{\"text\":\"...\",\"type\":\"RELATED\"}]}. "
            + "Allowed types: RELATED, LONG_TAIL, QUESTION. Do not claim a keyword is trending.";

        try {
            String content;
            if (apiKey == null || apiKey.isBlank()) {
                content = ManualAiSupport.responseOrRequest(prompt);
            } else {
                String raw = client.post().uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("model", model, "temperature", 0.3,
                        "messages", List.of(
                            Map.of("role", "system", "content", "You are a careful YouTube keyword researcher."),
                            Map.of("role", "user", "content", prompt))))
                    .retrieve().body(String.class);
                JsonNode root = mapper.readTree(raw);
                content = root.path("choices").path(0).path("message").path("content").asText();
            }
            if (content.isBlank()) throw new IllegalStateException("OpenAI returned an empty keyword response");
            JsonNode items = mapper.readTree(content).path("keywords");
            List<KeywordSuggestion> result = new ArrayList<>();
            for (JsonNode item : items) {
                String text = item.path("text").asText("").trim();
                if (text.isBlank()) continue;
                KeywordType type;
                try { type = KeywordType.valueOf(item.path("type").asText("RELATED").toUpperCase(Locale.ROOT)); }
                catch (IllegalArgumentException ex) { type = KeywordType.RELATED; }
                if (type == KeywordType.SEED || type == KeywordType.TRENDING) type = KeywordType.RELATED;
                result.add(new KeywordSuggestion(text, type));
            }
            return result.stream().limit(limit).toList();
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("OpenAI Keyword Generation request or response failed", ex);
        }
    }
}
