package com.example.youtubetrend.analysis.service;

import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.common.exception.ManualAiSupport;
import com.example.youtubetrend.collection.model.CollectedVideo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

@Component
public class OpenAiVideoAnalysisProvider implements VideoAnalysisProvider {
    private static final Logger log = LoggerFactory.getLogger(OpenAiVideoAnalysisProvider.class);
    private static final int MAX_ATTEMPTS = 3;
    private static final long INITIAL_BACKOFF_MILLIS = 500;

    private final RestClient client;
    private final ObjectMapper mapper;
    private final String model;
    private final String apiKey;

    public OpenAiVideoAnalysisProvider(
        @Value("${app.analysis.base-url:https://api.openai.com/v1}") String baseUrl,
        @Value("${app.analysis.api-key:}") String apiKey,
        @Value("${app.analysis.model:gpt-4.1-mini}") String model,
        ObjectMapper mapper
    ) {
        this.apiKey = apiKey;
        this.client = RestClient.builder().baseUrl(baseUrl)
            .defaultHeader("Authorization", "Bearer " + (apiKey == null ? "" : apiKey)).build();
        this.mapper = mapper;
        this.model = model;
    }

    @Override
    public AnalysisDraft analyze(Channel channel, CollectedVideo video) {
        String prompt = """
            Analyze this public YouTube metadata for a creator research workflow.
            Channel niche: %s; description: %s; pillars: %s; target language: %s; market: %s.
            Video title: %s. Description: %s. Views: %d. Published: %s.
            Return ONLY JSON with topic, summary, audienceFit, hook, contentAngle, formatSuggestion.
            Do not invent transcript content, factual claims or audience data; mark uncertainty.
            """.formatted(channel.getNiche(), clean(channel.getDescription(), 1000),
                channel.getContentPillars(), channel.getTargetLanguage(), channel.getTargetMarket(),
                video.getTitle(), clean(video.getDescription(), 2500), video.getViewCount(),
                video.getPublishedAt());

        try {
            String content;
            if (apiKey == null || apiKey.isBlank()) {
                content = ManualAiSupport.responseOrRequest(prompt);
            } else {
                content = requestAnalysis(prompt);
            }
            if (content == null || content.isBlank()) {
                throw new IllegalStateException("OpenAI returned an empty analysis response");
            }
            JsonNode result = mapper.readTree(content);
            return new AnalysisDraft(
                required(result, "topic", 300),
                required(result, "summary", 6000),
                required(result, "audienceFit", 12000),
                required(result, "hook", 12000),
                required(result, "contentAngle", 12000),
                required(result, "formatSuggestion", 12000)
            );
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("OpenAI AI Analysis response was invalid", ex);
        }
    }

    private String requestAnalysis(String prompt) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                String raw = client.post().uri("/chat/completions").contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("model", model, "temperature", 0.2,
                        "messages", List.of(
                            Map.of("role", "system", "content",
                                "You are a cautious YouTube content analyst. Metadata is not a transcript."),
                            Map.of("role", "user", "content", prompt))))
                    .retrieve().body(String.class);

                if (raw == null || raw.isBlank()) {
                    throw new IllegalStateException("OpenAI returned an empty HTTP response");
                }
                JsonNode root = mapper.readTree(raw);
                JsonNode message = root.path("choices").path(0).path("message").path("content");
                if (!message.isTextual() || message.asText().isBlank()) {
                    throw new IllegalStateException("OpenAI response did not contain choices[0].message.content");
                }
                return message.asText();
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                if (!isRetryableStatus(status) || attempt == MAX_ATTEMPTS) {
                    log.warn("OpenAI analysis request failed with HTTP {} after {} attempt(s)", status, attempt);
                    throw new IllegalStateException(
                        "OpenAI AI Analysis failed with HTTP " + status
                            + (isRetryableStatus(status) ? " after " + attempt + " attempts" : ""), ex);
                }
                log.warn("Temporary OpenAI analysis failure (HTTP {}); retrying attempt {}/{}",
                    status, attempt + 1, MAX_ATTEMPTS);
                pause(attempt);
            } catch (ResourceAccessException ex) {
                if (attempt == MAX_ATTEMPTS) {
                    log.warn("OpenAI analysis connection failed after {} attempts", attempt);
                    throw new IllegalStateException(
                        "Could not connect to OpenAI AI Analysis after " + attempt + " attempts", ex);
                }
                log.warn("Temporary OpenAI analysis connection failure; retrying attempt {}/{}",
                    attempt + 1, MAX_ATTEMPTS);
                pause(attempt);
            } catch (IllegalStateException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new IllegalStateException("OpenAI AI Analysis response was invalid", ex);
            }
        }
        throw new IllegalStateException("OpenAI AI Analysis request failed");
    }

    private boolean isRetryableStatus(int status) {
        return status == 408 || status == 429 || status >= 500;
    }

    private void pause(int attempt) {
        long backoff = INITIAL_BACKOFF_MILLIS * (1L << (attempt - 1));
        long jitter = java.util.concurrent.ThreadLocalRandom.current().nextLong(100, 301);
        try {
            Thread.sleep(backoff + jitter);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to retry OpenAI AI Analysis", ex);
        }
    }

    private String required(JsonNode node, String field, int max) throws Exception {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.isMissingNode()) {
            throw new IllegalStateException("OpenAI analysis response is missing " + field);
        }

        String text;
        if (value.isContainerNode()) {
            text = mapper.writeValueAsString(value);
            if (text.length() > max) {
                throw new IllegalStateException("OpenAI analysis response field " + field
                    + " exceeds the maximum length of " + max);
            }
        } else {
            text = value.asText("").trim();
            if (text.isBlank()) {
                throw new IllegalStateException("OpenAI analysis response is missing " + field);
            }
            text = clean(text, max);
        }
        return text;
    }

    private String clean(String value, int max) {
        if (value == null) return "";
        return value.length() > max ? value.substring(0, max) : value;
    }
}
