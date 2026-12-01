package com.example.youtubetrend.script.service;

import com.example.youtubetrend.analysis.model.VideoAnalysis;
import com.example.youtubetrend.common.exception.ManualAiSupport;
import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.collection.model.CollectedVideo;
import com.example.youtubetrend.opportunity.model.ContentOpportunity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.*;

@Component
public class OpenAiScriptGenerationProvider implements ScriptGenerationProvider {
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String model;
    private final String apiKey;

    public OpenAiScriptGenerationProvider(
        @Value("${app.script.openai.base-url:https://api.openai.com/v1}") String baseUrl,
        @Value("${app.script.openai.api-key:}") String apiKey,
        @Value("${app.script.openai.model:gpt-4.1-mini}") String model,
        ObjectMapper mapper
    ) {
        this.apiKey = apiKey;
        this.client = RestClient.builder().baseUrl(baseUrl)
            .defaultHeader("Authorization", "Bearer " + (apiKey == null ? "" : apiKey)).build();
        this.mapper = mapper;
        this.model = model;
    }

    @Override
    public GeneratedScript generate(Channel channel, ContentOpportunity opportunity,
                                    VideoAnalysis analysis, CollectedVideo source,
                                    VideoFormat format, int durationSeconds, String tone) {
        String formatGuidance = format == VideoFormat.LONG_FORM
            ? "Create a structured long-form narration with several substantial sections."
            : "Create a concise Shorts script: immediate hook, fast pacing, one clear idea, and concise ending.";
        String prompt = """
            Create a first-draft YouTube script. Return ONLY valid JSON with this shape:
            {"title":"...","hook":"...","sections":[{"heading":"...","narration":"...","visualNotes":"...","transition":"..."}],
             "closing":"...","researchNotes":["..."]}
            Format: %s. Target duration: %d seconds. Guidance: %s
            Channel: %s. Niche: %s. Description: %s. Audience age: %s-%s.
            Language: %s. Market: %s. Content pillars: %s. Requested tone: %s.
            Approved opportunity: %s. Rationale: %s. Suggested hook: %s. Suggested angle: %s.
            Saved analysis topic: %s. Summary: %s. Audience fit: %s. Analysis hook: %s. Angle: %s.
            Source video title: %s. Description: %s. Source channel: %s. URL: %s.
            Public metadata: views=%d, likes=%d, comments=%d, published=%s, durationSeconds=%d.
            Evidence limitation: this input contains public metadata and saved analysis only. No transcript or video viewing.
            Never invent statistics, quotations, experts, events, or scientific facts. Do not claim to have watched the video.
            Mark all claims requiring verification in researchNotes. Write narration in the channel language.
            """.formatted(format, durationSeconds, formatGuidance, channel.getName(), channel.getNiche(),
                safe(channel.getDescription()), safe(channel.getTargetAgeMin()), safe(channel.getTargetAgeMax()),
                channel.getTargetLanguage(), channel.getTargetMarket(), channel.getContentPillars(), safe(tone),
                opportunity.getTitle(), safe(opportunity.getRationale()), safe(opportunity.getSuggestedHook()),
                safe(opportunity.getSuggestedAngle()), analysis.getTopic(), safe(analysis.getSummary()),
                safe(analysis.getAudienceFit()), safe(analysis.getHook()), safe(analysis.getContentAngle()),
                source.getTitle(), safe(source.getDescription()), safe(source.getChannelTitle()), source.getVideoUrl(),
                source.getViewCount(), source.getLikeCount(), source.getCommentCount(), source.getPublishedAt(),
                source.getDurationSeconds());

        try {
            String response;
            if (apiKey == null || apiKey.isBlank()) {
                response = ManualAiSupport.responseOrRequest(prompt);
            } else {
                String raw = client.post().uri("/chat/completions").contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("model", model, "temperature", 0.4,
                        "messages", List.of(
                            Map.of("role", "system", "content", "You are a careful YouTube scriptwriter. Output valid JSON only."),
                            Map.of("role", "user", "content", prompt))))
                    .retrieve().body(String.class);
                JsonNode root = mapper.readTree(raw);
                response = root.path("choices").path(0).path("message").path("content").asText();
            }
            JsonNode json = mapper.readTree(response);
            List<GeneratedScript.Section> sections = new ArrayList<>();
            for (JsonNode item : json.path("sections")) {
                sections.add(new GeneratedScript.Section(required(item, "heading"),
                    required(item, "narration"), required(item, "visualNotes"),
                    item.path("transition").asText("")));
            }
            List<String> notes = new ArrayList<>();
            json.path("researchNotes").forEach(note -> notes.add(note.asText()));
            if (sections.isEmpty()) throw new IllegalStateException("OpenAI returned a script without sections");
            return new GeneratedScript(required(json, "title"), required(json, "hook"),
                sections, required(json, "closing"), notes);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("OpenAI Script Generation request or response failed", ex);
        }
    }

    @Override public String modelName() { return model; }

    private String required(JsonNode node, String field) {
        String value = node.path(field).asText("").trim();
        if (value.isBlank()) throw new IllegalStateException("OpenAI script response is missing " + field);
        return value;
    }
    private String safe(Object value) { return value == null ? "" : value.toString(); }
}