package com.example.youtubetrend.collection;

import com.example.youtubetrend.collection.model.CollectionStatus;
import com.example.youtubetrend.collection.repository.CollectedVideoRepository;
import com.example.youtubetrend.collection.repository.CollectionRunRepository;
import com.example.youtubetrend.collection.service.YouTubeApiClient;
import com.example.youtubetrend.keyword.model.Keyword;
import com.example.youtubetrend.keyword.model.KeywordSource;
import com.example.youtubetrend.keyword.model.KeywordType;
import com.example.youtubetrend.keyword.repository.KeywordRepository;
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
        "spring.datasource.url=jdbc:h2:mem:collection-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.youtube.api-key=test-api-key",
        "app.youtube.keywords-per-round=5"
    }
)
@AutoConfigureTestRestTemplate
class YouTubeCollectionIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private KeywordRepository keywords;
    @Autowired private CollectionRunRepository runs;
    @Autowired private CollectedVideoRepository videos;
    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private YouTubeApiClient youtube;

    @Test
    void shouldCollectDeduplicateFilterAndPersistVideos() throws Exception {
        UUID channelId = createChannel();
        addKeywords(channelId, 6);

        when(youtube.searchVideoIds(anyString(), eq("VN"), eq("vi")))
            .thenReturn(List.of("video-1", "video-1", "video-2"));
        when(youtube.getVideos(anyList())).thenReturn(videoDetails(
            video("video-1", "Qualified video", 100_000, 5_000, 500, 10),
            video("video-2", "Low view video", 50, 2, 0, 10)
        ));

        ResponseEntity<Map> response = rest.postForEntity(
            "/api/channels/" + channelId + "/collection-runs", null, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        UUID runId = UUID.fromString(response.getBody().get("id").toString());
        assertEquals("COMPLETED", response.getBody().get("status"), "Collection failure: " + response.getBody().get("failureReason"));
        assertEquals(1, response.getBody().get("roundsExecuted"));
        assertEquals(5, response.getBody().get("keywordsSearched"));
        assertEquals(2, response.getBody().get("videosFound"));
        assertEquals(1, response.getBody().get("videosQualified"));
        assertEquals(1, videos.findByCollectionRunIdOrderByOpportunityScoreDesc(runId).size());

        ResponseEntity<List> channelVideos = rest.getForEntity(
            "/api/channels/" + channelId + "/collected-videos", List.class);
        assertEquals(HttpStatus.OK, channelVideos.getStatusCode());
        assertEquals(1, channelVideos.getBody().size());
        Map<?, ?> saved = (Map<?, ?>) channelVideos.getBody().getFirst();
        assertEquals("video-1", saved.get("youtubeVideoId"));
        assertEquals("https://www.youtube.com/watch?v=video-1", saved.get("videoUrl"));
        assertTrue(List.of("seed keyword 0", "seed keyword 1", "seed keyword 2",
            "seed keyword 3", "seed keyword 4", "seed keyword 5").contains(saved.get("matchedKeyword")));

        ResponseEntity<List> runVideos = rest.getForEntity(
            "/api/collection-runs/" + runId + "/videos", List.class);
        assertEquals(HttpStatus.OK, runVideos.getStatusCode());
        assertEquals(1, runVideos.getBody().size());

        verify(youtube, times(5)).searchVideoIds(anyString(), eq("VN"), eq("vi"));
        verify(youtube, times(1)).getVideos(List.of("video-1", "video-2"));
    }

    @Test
    void shouldFinishWithNoResultWhenChannelHasNoActiveKeywords() {
        UUID channelId = createChannel();

        ResponseEntity<Map> response = rest.postForEntity(
            "/api/channels/" + channelId + "/collection-runs", null, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("NO_RESULT", response.getBody().get("status"), "Collection failure: " + response.getBody().get("failureReason"));
        assertEquals(0, response.getBody().get("keywordsSearched"));
        assertEquals(0, response.getBody().get("videosFound"));
        verifyNoInteractions(youtube);
    }

    @Test
    void shouldMarkRunLowQualityWhenSearchResultsDoNotMeetThreshold() throws Exception {
        UUID channelId = createChannel();
        addKeywords(channelId, 1);
        when(youtube.searchVideoIds(anyString(), anyString(), anyString()))
            .thenReturn(List.of("too-new"));
        when(youtube.getVideos(anyList())).thenReturn(videoDetails(
            video("too-new", "Low view video", 50, 2, 0, 10)
        ));

        ResponseEntity<Map> response = rest.postForEntity(
            "/api/channels/" + channelId + "/collection-runs", null, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("LOW_QUALITY", response.getBody().get("status"), "Collection failure: " + response.getBody().get("failureReason"));
        assertEquals(1, response.getBody().get("videosFound"));
        assertEquals(0, response.getBody().get("videosQualified"));
        UUID runId = UUID.fromString(response.getBody().get("id").toString());
        assertTrue(videos.findByCollectionRunIdOrderByOpportunityScoreDesc(runId).isEmpty());
    }

    @Test
    void shouldReturnNotFoundForUnknownChannelAndUnknownRun() {
        UUID unknownId = UUID.randomUUID();

        assertEquals(HttpStatus.NOT_FOUND, rest.postForEntity(
            "/api/channels/" + unknownId + "/collection-runs", null, String.class).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, rest.getForEntity(
            "/api/channels/" + unknownId + "/collected-videos", String.class).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, rest.getForEntity(
            "/api/collection-runs/" + unknownId + "/videos", String.class).getStatusCode());
    }

    private UUID createChannel() {
        Map<String, Object> request = Map.ofEntries(
            Map.entry("name", "Vietnam Science"),
            Map.entry("niche", "Science"),
            Map.entry("description", "Vietnamese science explainers"),
            Map.entry("targetAgeMin", 18),
            Map.entry("targetAgeMax", 35),
            Map.entry("targetLanguage", "Vietnamese"),
            Map.entry("targetMarket", "Vietnam"),
            Map.entry("targetDurationMin", 5),
            Map.entry("targetDurationMax", 15),
            Map.entry("contentPillars", List.of("Space", "Science")),
            Map.entry("videoFormats", List.of("LONG_FORM", "SHORTS"))
        );
        ResponseEntity<Map> response = rest.postForEntity("/api/channels", request, Map.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return UUID.fromString(response.getBody().get("id").toString());
    }

    private void addKeywords(UUID channelId, int count) {
        for (int i = 0; i < count; i++) {
            keywords.save(new Keyword(channelId, "seed keyword " + i,
                KeywordType.SEED, KeywordSource.USER));
        }
    }

    private Map<String, Object> video(String id, String title, long views, long likes,
                                      long comments, int ageDays) {
        OffsetDateTime published = OffsetDateTime.now(ZoneOffset.UTC).minusDays(ageDays);
        return Map.of(
            "id", id,
            "snippet", Map.of(
                "title", title,
                "description", "Description for " + title,
                "channelTitle", "Source Channel",
                "publishedAt", published.toString(),
                "thumbnails", Map.of("high", Map.of("url", "https://img.example/" + id + ".jpg"))
            ),
            "statistics", Map.of(
                "viewCount", Long.toString(views),
                "likeCount", Long.toString(likes),
                "commentCount", Long.toString(comments)
            ),
            "contentDetails", Map.of("duration", "PT8M30S")
        );
    }

    private JsonNode videoDetails(Map<String, Object>... items) throws Exception {
        return objectMapper.readTree(objectMapper.writeValueAsBytes(Map.of("items", List.of(items))));
    }
}
