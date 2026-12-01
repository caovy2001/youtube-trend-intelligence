package com.example.youtubetrend.collection;

import com.example.youtubetrend.collection.service.YouTubeApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:collection-failure-recovery-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.keyword.provider=rule-based",
        "app.youtube.api-key=test-api-key",
        "app.youtube.keywords-per-round=5",
        "app.youtube.minimum-views=100"
    }
)
@AutoConfigureTestRestTemplate
class CollectionFailureRecoveryIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private YouTubeApiClient youtube;

    @Test
    void shouldPersistUpstreamFailureAndRecoverOnTheNextCollectionAttempt() throws Exception {
        UUID channelId = createChannel();
        ResponseEntity<List> keywords = rest.postForEntity(
            "/api/channels/" + channelId + "/keywords/generate",
            Map.of("seedKeywords", List.of("space telescope"), "maxResults", 1),
            List.class
        );
        assertEquals(HttpStatus.CREATED, keywords.getStatusCode());
        assertEquals(1, keywords.getBody().size());

        when(youtube.searchVideoIds(anyString(), eq("VN"), eq("vi")))
            .thenThrow(new IllegalStateException("YouTube API quota exceeded"))
            .thenReturn(List.of("recovery-video-001"));
        when(youtube.getVideos(anyList())).thenReturn(videoDetails());

        ResponseEntity<Map> failed = rest.postForEntity(
            "/api/channels/" + channelId + "/collection-runs", null, Map.class
        );
        assertEquals(HttpStatus.OK, failed.getStatusCode());
        assertNotNull(failed.getBody());
        UUID failedRunId = UUID.fromString(failed.getBody().get("id").toString());
        assertEquals("FAILED", failed.getBody().get("status"));
        assertTrue(failed.getBody().get("failureReason").toString()
            .contains("YouTube API quota exceeded"));
        assertEquals(0, ((Number) failed.getBody().get("videosQualified")).intValue());

        ResponseEntity<List> failedRunVideos = rest.getForEntity(
            "/api/collection-runs/" + failedRunId + "/videos", List.class
        );
        assertEquals(HttpStatus.OK, failedRunVideos.getStatusCode());
        assertTrue(failedRunVideos.getBody().isEmpty());

        ResponseEntity<Map> recovered = rest.postForEntity(
            "/api/channels/" + channelId + "/collection-runs", null, Map.class
        );
        assertEquals(HttpStatus.OK, recovered.getStatusCode());
        assertNotNull(recovered.getBody());
        UUID recoveredRunId = UUID.fromString(recovered.getBody().get("id").toString());
        assertNotEquals(failedRunId, recoveredRunId);
        assertEquals("COMPLETED", recovered.getBody().get("status"));
        assertEquals(1, ((Number) recovered.getBody().get("videosQualified")).intValue());

        ResponseEntity<List> recoveredVideos = rest.getForEntity(
            "/api/collection-runs/" + recoveredRunId + "/videos", List.class
        );
        assertEquals(HttpStatus.OK, recoveredVideos.getStatusCode());
        assertEquals(1, recoveredVideos.getBody().size());

        verify(youtube, times(2)).searchVideoIds("space telescope", "VN", "vi");
        verify(youtube, times(1)).getVideos(List.of("recovery-video-001"));
    }

    private UUID createChannel() {
        Map<String, Object> request = Map.ofEntries(
            Map.entry("name", "Vietnam Space Science"),
            Map.entry("niche", "Science"),
            Map.entry("description", "Vietnamese space explainers"),
            Map.entry("targetAgeMin", 18),
            Map.entry("targetAgeMax", 35),
            Map.entry("targetLanguage", "Vietnamese"),
            Map.entry("targetMarket", "Vietnam"),
            Map.entry("targetDurationMin", 5),
            Map.entry("targetDurationMax", 15),
            Map.entry("contentPillars", List.of("Space", "Astronomy")),
            Map.entry("videoFormats", List.of("LONG_FORM", "SHORTS"))
        );
        ResponseEntity<Map> response = rest.postForEntity("/api/channels", request, Map.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return UUID.fromString(response.getBody().get("id").toString());
    }

    private JsonNode videoDetails() throws Exception {
        Map<String, Object> video = Map.of(
            "id", "recovery-video-001",
            "snippet", Map.of(
                "title", "Space Telescope Discoveries",
                "description", "A public metadata description.",
                "channelTitle", "Astronomy Source",
                "publishedAt", OffsetDateTime.now(ZoneOffset.UTC).minusDays(10).toString(),
                "thumbnails", Map.of("high", Map.of("url", "https://img.example/recovery-video-001.jpg"))
            ),
            "statistics", Map.of(
                "viewCount", "200000",
                "likeCount", "15000",
                "commentCount", "1000"
            ),
            "contentDetails", Map.of("duration", "PT8M30S")
        );
        return objectMapper.readTree(objectMapper.writeValueAsBytes(Map.of("items", List.of(video))));
    }
}
