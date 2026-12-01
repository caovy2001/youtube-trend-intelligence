package com.example.youtubetrend.keyword;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:keyword-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.keyword.provider=rule-based"
    }
)
@AutoConfigureTestRestTemplate
class KeywordControllerIntegrationTest {
    @Autowired
    private TestRestTemplate rest;

    @Test
    void shouldGenerateDeduplicateAndPersistKeywords() {
        UUID channelId = createChannel();
        Map<String, Object> request = Map.of(
            "seedKeywords", List.of("Black Hole", "Space Exploration"),
            "maxResults", 20
        );
        ResponseEntity<List> generated = rest.postForEntity(
            "/api/channels/" + channelId + "/keywords/generate", request, List.class);

        assertEquals(HttpStatus.CREATED, generated.getStatusCode());
        assertNotNull(generated.getBody());
        assertFalse(generated.getBody().isEmpty());
        boolean containsSeed = false;
        for (Object item : generated.getBody()) {
            if (item instanceof Map<?, ?> keyword && "Black Hole".equals(keyword.get("text"))) {
                containsSeed = true;
                break;
            }
        }
        assertTrue(containsSeed);

        ResponseEntity<List> listed = rest.getForEntity(
            "/api/channels/" + channelId + "/keywords", List.class);
        assertEquals(HttpStatus.OK, listed.getStatusCode());
        assertEquals(generated.getBody().size(), listed.getBody().size());

        ResponseEntity<List> repeated = rest.postForEntity(
            "/api/channels/" + channelId + "/keywords/generate", request, List.class);
        assertEquals(HttpStatus.CREATED, repeated.getStatusCode());
        assertNotNull(repeated.getBody());
        assertTrue(repeated.getBody().isEmpty());

        ResponseEntity<List> afterRepeat = rest.getForEntity(
            "/api/channels/" + channelId + "/keywords", List.class);
        assertEquals(listed.getBody().size(), afterRepeat.getBody().size());
    }

    @Test
    void shouldRejectInvalidGenerationRequests() {
        UUID channelId = createChannel();
        String url = "/api/channels/" + channelId + "/keywords/generate";

        assertEquals(HttpStatus.BAD_REQUEST, postStatus(
            url, Map.of("seedKeywords", List.of(" "))));
        assertEquals(HttpStatus.BAD_REQUEST, postStatus(
            url, Map.of("seedKeywords", List.of("valid"), "maxResults", 0)));
        assertEquals(HttpStatus.BAD_REQUEST, postStatus(
            url, Map.of("seedKeywords", List.of("valid"), "maxResults", 51)));
    }

    @Test
    void shouldReturnNotFoundForUnknownChannel() {
        UUID unknownId = UUID.randomUUID();
        String keywordsUrl = "/api/channels/" + unknownId + "/keywords";

        assertEquals(HttpStatus.NOT_FOUND, rest.getForEntity(
            keywordsUrl, String.class).getStatusCode());

        assertEquals(HttpStatus.NOT_FOUND, postStatus(
            "/api/channels/" + unknownId + "/keywords/generate",
            Map.of("seedKeywords", List.of("space"))));
    }

    private HttpStatusCode postStatus(String url, Map<String, Object> request) {
        return rest.postForEntity(url, request, String.class).getStatusCode();
    }

    private UUID createChannel() {
        Map<String, Object> request = Map.ofEntries(
            Map.entry("name", "Science Channel"),
            Map.entry("niche", "Science"),
            Map.entry("description", "Science explainers"),
            Map.entry("targetAgeMin", 18),
            Map.entry("targetAgeMax", 35),
            Map.entry("targetLanguage", "English"),
            Map.entry("targetMarket", "Global"),
            Map.entry("targetDurationMin", 5),
            Map.entry("targetDurationMax", 15),
            Map.entry("contentPillars", List.of("Space", "Physics")),
            Map.entry("videoFormats", List.of("LONG_FORM", "SHORTS"))
        );
        ResponseEntity<Map> response = rest.postForEntity("/api/channels", request, Map.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return UUID.fromString(response.getBody().get("id").toString());
    }
}