package com.example.youtubetrend.analysis.service;

import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.collection.model.CollectedVideo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenAiVideoAnalysisProviderTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void preservesStructuredAnalysisFieldsReturnedByManualChatGptOrOpenAi() throws Exception {
        Map<String, Object> responseContent = Map.of(
            "topic", "AI education",
            "summary", "Children are introduced to AI, programming and robotics.",
            "audienceFit", Map.of(
                "score", "High (estimated)",
                "targetAudience", List.of("Vietnamese AI viewers", "Parents", "Students"),
                "reason", "Connects AI education to future skills.",
                "uncertainty", "No verified audience analytics."
            ),
            "hook", Map.of(
                "type", "International comparison",
                "suggestedHook", "Will Vietnam's students keep pace?",
                "strength", "Creates curiosity.",
                "uncertainty", "Not validated by retention data."
            ),
            "contentAngle", Map.of(
                "primary", "AI education and national competitiveness.",
                "secondary", List.of("Early exposure", "Teacher preparation"),
                "differentiationOpportunity", "Compare hypothetical learning journeys.",
                "uncertainty", "Policy differences require verification."
            ),
            "formatSuggestion", Map.of(
                "recommendedFormat", "Narrative technology explainer",
                "structure", List.of(
                    Map.of("section", "Opening", "purpose", "Introduce the question."),
                    Map.of("section", "Conclusion", "purpose", "Summarize the implications.")
                ),
                "visualStyle", "Futuristic documentary",
                "tone", "Curious and informative",
                "suggestedDuration", "8–12 minutes"
            )
        );
        String content = mapper.writeValueAsString(responseContent);
        String providerResponse = mapper.writeValueAsString(Map.of(
            "choices", List.of(Map.of("message", Map.of("content", content)))
        ));

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            byte[] body = providerResponse.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();

        try {
            OpenAiVideoAnalysisProvider provider = new OpenAiVideoAnalysisProvider(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "test-key", "test-model", mapper
            );
            Channel channel = new Channel(
                "AI Channel", "AI & Technology", "Technology explainers",
                18, 35, "Vietnamese", "Vietnam", 8, 15,
                Set.of("AI", "Technology"), Set.of(VideoFormat.LONG_FORM)
            );
            CollectedVideo video = new CollectedVideo(
                java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
                "video-1", "AI education", "Public metadata description",
                "Source Channel", OffsetDateTime.now(ZoneOffset.UTC).minusDays(7),
                "https://img.example/video-1.jpg", 25000, 1500, 80,
                600, 3500.0, 0.0632, 42.5, "AI"
            );

            AnalysisDraft draft = provider.analyze(channel, video);

            JsonNode audienceFit = mapper.readTree(draft.audienceFit());
            JsonNode hook = mapper.readTree(draft.hook());
            JsonNode contentAngle = mapper.readTree(draft.contentAngle());
            JsonNode formatSuggestion = mapper.readTree(draft.formatSuggestion());

            assertEquals("High (estimated)", audienceFit.path("score").asText());
            assertEquals(3, audienceFit.path("targetAudience").size());
            assertEquals("International comparison", hook.path("type").asText());
            assertTrue(contentAngle.path("secondary").isArray());
            assertEquals("Narrative technology explainer", formatSuggestion.path("recommendedFormat").asText());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void retriesTemporaryOpenAiServerErrorsAndSucceeds() throws Exception {
        String content = mapper.writeValueAsString(Map.of(
            "topic", "AI education", "summary", "Summary",
            "audienceFit", "Good fit", "hook", "A question",
            "contentAngle", "Compare approaches", "formatSuggestion", "Long-form"
        ));
        String success = mapper.writeValueAsString(Map.of(
            "choices", List.of(Map.of("message", Map.of("content", content)))
        ));
        java.util.concurrent.atomic.AtomicInteger requests = new java.util.concurrent.atomic.AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            // Simulate one transient upstream failure before returning a successful response.
            int attempt = requests.incrementAndGet();
            byte[] body = (attempt == 1 ? "{\"error\":\"temporary\"}" : success)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(attempt == 1 ? 503 : 200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            OpenAiVideoAnalysisProvider provider = new OpenAiVideoAnalysisProvider(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "test-key", "test-model", mapper
            );
            Channel channel = new Channel(
                "AI Channel", "AI & Technology", "Technology explainers",
                18, 35, "Vietnamese", "Vietnam", 8, 15,
                Set.of("AI", "Technology"), Set.of(VideoFormat.LONG_FORM)
            );
            CollectedVideo video = new CollectedVideo(
                java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
                "video-1", "AI education", "Public metadata description",
                "Source Channel", OffsetDateTime.now(ZoneOffset.UTC).minusDays(7),
                "https://img.example/video-1.jpg", 25000, 1500, 80,
                600, 3500.0, 0.0632, 42.5, "AI"
            );

            AnalysisDraft draft = provider.analyze(channel, video);

            assertEquals("AI education", draft.topic());
            assertEquals(2, requests.get());
        } finally {
            server.stop(0);
        }
    }
}
