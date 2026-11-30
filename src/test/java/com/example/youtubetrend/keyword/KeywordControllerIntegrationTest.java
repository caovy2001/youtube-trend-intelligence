package com.example.youtubetrend.keyword;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpStatus;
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
        assertTrue(generated.getBody().stream()
            .map(item -> (Map<?, ?>) item)
            .anyMatch(item -> "Black Hole".equals(item.get("text"))));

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

        assertEquals(HttpStatus.BAD_REQUEST, rest.postForEntity(
            "/api/channels/" + channelId + "/keywords/generate",
            Map.of("seedKeywords", List.of(" ")), List.class).getStatusCode());

        assertEquals(HttpStatus.BAD_REQUEST, rest.postForEntity(
            "/api/channels/" + channelId + "/keywords/generate",
            Map.of("seedKeywords", List.of("valid"), "maxResults", 0), List.class).getStatusCode());

        assertEquals(HttpStatus.BAD_REQUEST, rest.postForEntity(
            "/api/channels/" + channelId + "/keywords/generate",
            Map.of("seedKeywords", List.of("valid"), "maxResults", 51), List.class).getStatusCode());
    }

    @Test
    void shouldReturnNotFoundForUnknownChannel() {
        UUID unknownId = UUID.randomUUID();

        assertEquals(HttpStatus.NOT_FOUND, rest.getForEntity(
            "/api/channels/" + unknownId + "/keywords", List.class).getStatusCode());

        assertEquals(HttpStatus.NOT_FOUND, rest.postForEntity(
            "/api/channels/" + unknownId + "/keywords/generate",
            Map.of("seedKeywords", List.of("space")), List.class).getStatusCode());
    }

    private UUID createChannel() {
        Map<String, Object> request = Map.of(
            "name", "Science Channel",
            "niche", "Science",
            "description", "Science explainers",
            "targetAgeMin", 18,
            "targetAgeMax", 35,
            "targetLanguage", "English",
            "targetMarket", "Global",
            "targetDurationMin", 5,
            "targetDurationMax", 15,
            "contentPillars", List.of("Space", "Physics"),
            "videoFormats", List.of("LONG_FORM", "SHORTS")
        );
        ResponseEntity<Map> response = rest.postForEntity("/api/channels", request, Map.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return UUID.fromString(response.getBody().get("id").toString());
    }
}
