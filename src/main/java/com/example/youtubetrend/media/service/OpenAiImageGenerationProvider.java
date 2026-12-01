package com.example.youtubetrend.media.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.example.youtubetrend.common.exception.ManualAiSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.Base64;
import java.util.Map;

@Component
public class OpenAiImageGenerationProvider implements ImageGenerationProvider {
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String model;

    public OpenAiImageGenerationProvider(
        @Value("${app.media.openai.base-url:https://api.openai.com/v1}") String baseUrl,
        @Value("${app.media.openai.api-key:}") String apiKey,
        @Value("${app.media.openai.model:gpt-image-2.5-flare}") String model,
        ObjectMapper mapper) {
        this.apiKey = apiKey;
        this.model = model;
        this.mapper = mapper;
        this.client = RestClient.builder().baseUrl(baseUrl)
            .defaultHeader("Authorization", "Bearer " + (apiKey == null ? "" : apiKey)).build();
    }

    @Override
    public GeneratedImage generate(String prompt, String size, String quality) {
        if (apiKey == null || apiKey.isBlank()) {
            return new GeneratedImage(ManualAiSupport.imageOrRequest(prompt), "image/png");
        }
        try {
            String response = client.post().uri("/images/generations")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("model", model, "prompt", prompt, "size", size,
                    "quality", quality, "output_format", "png"))
                .retrieve().body(String.class);
            JsonNode root = mapper.readTree(response);
            String encoded = root.path("data").path(0).path("b64_json").asText("");
            if (encoded.isBlank()) throw new IllegalStateException("OpenAI Images API returned no image data");
            byte[] bytes = Base64.getDecoder().decode(encoded);
            if (bytes.length == 0) throw new IllegalStateException("OpenAI Images API returned an empty image");
            return new GeneratedImage(bytes, "image/png");
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("OpenAI image generation failed", ex);
        }
    }

    @Override public String modelName() { return model; }
}