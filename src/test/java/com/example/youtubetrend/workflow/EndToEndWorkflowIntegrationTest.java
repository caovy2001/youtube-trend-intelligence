package com.example.youtubetrend.workflow;

import com.example.youtubetrend.collection.service.YouTubeApiClient;
import com.example.youtubetrend.analysis.service.AnalysisDraft;
import com.example.youtubetrend.analysis.service.VideoAnalysisProvider;
import com.example.youtubetrend.media.service.GeneratedImage;
import com.example.youtubetrend.media.service.ImageGenerationProvider;
import com.example.youtubetrend.media.service.GeneratedSeoMetadata;
import com.example.youtubetrend.media.service.SeoGenerationProvider;
import com.example.youtubetrend.publishing.service.YouTubeAnalyticsApiClient;
import com.example.youtubetrend.video.service.VideoRenderer;
import com.example.youtubetrend.script.service.GeneratedScript;
import com.example.youtubetrend.script.service.ScriptGenerationProvider;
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
import java.time.LocalDate;
import java.nio.file.Path;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.nio.file.Files;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:end-to-end-workflow-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.keyword.provider=rule-based",
        "app.youtube.api-key=test-api-key",
        "app.youtube.keywords-per-round=5",
        "app.youtube.minimum-views=100",
        "app.analysis.api-key=",
        "app.youtube.oauth.client-id=test-client",
        "app.youtube.oauth.client-secret=test-secret",
        "app.youtube.oauth.redirect-uri=http://localhost/oauth/callback",
        "app.youtube.oauth.encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
    }
)
@AutoConfigureTestRestTemplate
class EndToEndWorkflowIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private com.fasterxml.jackson.databind.ObjectMapper jackson2ObjectMapper;

    @MockitoBean private YouTubeApiClient youtube;
    @MockitoBean private com.example.youtubetrend.publishing.service.YouTubeApiClient publishingYoutube;
    @MockitoBean private VideoAnalysisProvider analysisProvider;
    @MockitoBean private ImageGenerationProvider imageProvider;
    @MockitoBean private VideoRenderer videoRenderer;
    @MockitoBean private ScriptGenerationProvider scriptProvider;
    @MockitoBean private SeoGenerationProvider seoProvider;
    @MockitoBean private YouTubeAnalyticsApiClient analyticsClient;

    @Test
    void shouldRunCompleteWorkflowFromChannelSetupThroughHumanApproval() throws Exception {
        UUID channelId = createChannel();

        ResponseEntity<List> generatedKeywords = rest.postForEntity(
            "/api/channels/" + channelId + "/keywords/generate",
            Map.of("seedKeywords", List.of("space telescope"), "maxResults", 1),
            List.class
        );
        assertEquals(HttpStatus.CREATED, generatedKeywords.getStatusCode());
        assertNotNull(generatedKeywords.getBody());
        assertEquals(1, generatedKeywords.getBody().size());

        when(youtube.searchVideoIds(anyString(), eq("VN"), eq("vi")))
            .thenReturn(List.of("e2e-space-001"));
        when(youtube.getVideos(anyList())).thenReturn(videoDetails());

        ResponseEntity<Map> collection = rest.postForEntity(
            "/api/channels/" + channelId + "/collection-runs", null, Map.class
        );
        assertEquals(HttpStatus.OK, collection.getStatusCode());
        assertNotNull(collection.getBody());
        UUID runId = UUID.fromString(collection.getBody().get("id").toString());
        assertEquals("COMPLETED", collection.getBody().get("status"),
            "Collection did not complete: " + collection.getBody().get("failureReason"));

        ResponseEntity<List> collectedVideos = rest.getForEntity(
            "/api/collection-runs/" + runId + "/videos", List.class
        );
        assertEquals(HttpStatus.OK, collectedVideos.getStatusCode());
        assertEquals(1, collectedVideos.getBody().size());
        Map<?, ?> collectedVideo = (Map<?, ?>) collectedVideos.getBody().getFirst();
        assertEquals("e2e-space-001", collectedVideo.get("youtubeVideoId"));

        when(analysisProvider.analyze(any(), any())).thenReturn(new AnalysisDraft(
            "Space telescopes", "Metadata-based science topic analysis.",
            "Potential fit for science viewers.", "What can distant galaxies reveal?",
            "Explain the discovery through astronomy.", "LONG_FORM"
        ));
        ResponseEntity<List> analysis = rest.postForEntity(
            "/api/collection-runs/" + runId + "/analysis", null, List.class
        );
        assertEquals(HttpStatus.OK, analysis.getStatusCode());
        assertEquals(1, analysis.getBody().size());
        Map<?, ?> analyzedVideo = (Map<?, ?>) analysis.getBody().getFirst();
        assertEquals("OPENAI", analyzedVideo.get("analysisProvider"));
        assertTrue(analyzedVideo.get("evidenceJson").toString()
            .contains("No transcript analysis was performed"));

        ResponseEntity<List> analysisList = rest.getForEntity(
            "/api/collection-runs/" + runId + "/analysis", List.class
        );
        assertEquals(1, analysisList.getBody().size());

        ResponseEntity<List> scoring = rest.postForEntity(
            "/api/collection-runs/" + runId + "/topic-scores", null, List.class
        );
        assertEquals(HttpStatus.OK, scoring.getStatusCode());
        assertEquals(1, scoring.getBody().size());
        Map<?, ?> score = (Map<?, ?>) scoring.getBody().getFirst();
        double totalScore = ((Number) score.get("totalScore")).doubleValue();
        assertTrue(totalScore >= 50.0 && totalScore <= 100.0,
            "Expected a valid opportunity score, got " + totalScore);

        ResponseEntity<List> opportunities = rest.postForEntity(
            "/api/collection-runs/" + runId + "/opportunities?minScore=50", null, List.class
        );
        assertEquals(HttpStatus.OK, opportunities.getStatusCode());
        assertEquals(1, opportunities.getBody().size());
        Map<?, ?> opportunity = (Map<?, ?>) opportunities.getBody().getFirst();
        assertEquals("PENDING", opportunity.get("reviewStatus"));
        assertEquals("e2e-space-001", collectedVideo.get("youtubeVideoId"));
        UUID opportunityId = UUID.fromString(opportunity.get("id").toString());

        ResponseEntity<Map> prematureScript = rest.postForEntity(
            "/api/opportunities/" + opportunityId + "/scripts",
            Map.of("format", "LONG_FORM"), Map.class
        );
        assertEquals(HttpStatus.BAD_REQUEST, prematureScript.getStatusCode());
        assertEquals("Only APPROVED opportunities can generate scripts",
            prematureScript.getBody().get("message"));

        ResponseEntity<List> pending = rest.getForEntity(
            "/api/channels/" + channelId + "/opportunities?status=PENDING", List.class
        );
        assertEquals(1, pending.getBody().size());

        ResponseEntity<Map> approval = rest.postForEntity(
            "/api/opportunities/" + opportunityId + "/review",
            Map.of("status", "APPROVED", "note", "End-to-end QA approved"),
            Map.class
        );
        assertEquals(HttpStatus.OK, approval.getStatusCode());
        assertEquals("APPROVED", approval.getBody().get("reviewStatus"));
        assertEquals("End-to-end QA approved", approval.getBody().get("reviewNote"));
        assertNotNull(approval.getBody().get("reviewedAt"));

        ResponseEntity<List> approved = rest.getForEntity(
            "/api/channels/" + channelId + "/opportunities?status=APPROVED", List.class
        );
        assertEquals(1, approved.getBody().size());

        when(scriptProvider.modelName()).thenReturn("gpt-test");
        when(scriptProvider.generate(any(), any(), any(), any(), any(), anyInt(), any()))
            .thenReturn(new GeneratedScript("A generated science draft", "What makes this discovery interesting?",
                List.of(new GeneratedScript.Section("Introduction", "Narration based on saved metadata",
                    "Create a diagram of a space telescope", "Let's look closer.")),
                "Subscribe for more science explainers.", List.of("Verify all factual claims.")));

        ResponseEntity<Map> generatedScript = rest.postForEntity(
            "/api/opportunities/" + opportunityId + "/scripts",
            Map.of("format", "LONG_FORM"), Map.class
        );
        assertEquals(HttpStatus.CREATED, generatedScript.getStatusCode());
        assertEquals("A generated science draft", generatedScript.getBody().get("title"));
        assertEquals(300, generatedScript.getBody().get("targetDurationSeconds"));
        assertEquals("OPENAI", generatedScript.getBody().get("provider"));
        assertEquals(opportunityId.toString(), generatedScript.getBody().get("opportunityId"));
        assertEquals("e2e-space-001", collectedVideo.get("youtubeVideoId"));
        assertTrue(generatedScript.getBody().get("evidenceNotice").toString()
            .contains("source video/transcript was not reviewed"));

        UUID scriptId = UUID.fromString(generatedScript.getBody().get("id").toString());
        ResponseEntity<Map> assetPlan = rest.postForEntity(
            "/api/scripts/" + scriptId + "/asset-plans", null, Map.class
        );
        assertEquals(HttpStatus.CREATED, assetPlan.getStatusCode());
        assertEquals("16:9", assetPlan.getBody().get("aspectRatio"));
        UUID assetPlanId = UUID.fromString(assetPlan.getBody().get("id").toString());

        when(imageProvider.modelName()).thenReturn("mock-image-model");
        when(imageProvider.generate(anyString(), anyString(), anyString()))
            .thenReturn(new GeneratedImage(new byte[] {1, 2, 3, 4}, "image/png"),
                new GeneratedImage(pngBytes(), "image/png"));
        ResponseEntity<Map> generatedMedia = rest.postForEntity(
            "/api/asset-plans/" + assetPlanId + "/items/1/generations", null, Map.class
        );
        assertEquals(HttpStatus.CREATED, generatedMedia.getStatusCode());
        assertEquals("PENDING", generatedMedia.getBody().get("reviewStatus"));
        UUID mediaId = UUID.fromString(generatedMedia.getBody().get("id").toString());

        ResponseEntity<Map> mediaApproval = rest.postForEntity(
            "/api/generated-media/" + mediaId + "/review",
            Map.of("status", "APPROVED", "note", "E2E approved asset"),
            Map.class
        );
        assertEquals(HttpStatus.OK, mediaApproval.getStatusCode());
        assertEquals("APPROVED", mediaApproval.getBody().get("reviewStatus"));

        when(imageProvider.modelName()).thenReturn("mock-image-model");
        ResponseEntity<Map> thumbnail = rest.postForEntity(
            "/api/asset-plans/" + assetPlanId + "/thumbnail",
            Map.of("prompt", "A cinematic space telescope thumbnail"), Map.class
        );
        assertEquals(HttpStatus.CREATED, thumbnail.getStatusCode());
        UUID thumbnailId = UUID.fromString(thumbnail.getBody().get("id").toString());
        ResponseEntity<Map> thumbnailApproval = rest.postForEntity(
            "/api/generated-media/" + thumbnailId + "/review",
            Map.of("status", "APPROVED", "note", "E2E thumbnail approved"), Map.class
        );
        assertEquals("APPROVED", thumbnailApproval.getBody().get("reviewStatus"));

        when(seoProvider.modelName()).thenReturn("mock-seo-model");
        when(seoProvider.generate(any())).thenReturn(new GeneratedSeoMetadata(
            "How Space Telescopes Reveal Galaxies",
            "A metadata-grounded science explainer about space telescopes.",
            List.of("space telescope", "astronomy"), List.of("#space", "#astronomy"),
            "What would you like a space telescope to discover next?"
        ));
        ResponseEntity<Map> seo = rest.postForEntity(
            "/api/asset-plans/" + assetPlanId + "/seo", null, Map.class
        );
        assertEquals(HttpStatus.CREATED, seo.getStatusCode());
        UUID metadataId = UUID.fromString(seo.getBody().get("id").toString());
        ResponseEntity<Map> seoApproval = rest.postForEntity(
            "/api/video-packaging/" + metadataId + "/review",
            Map.of("status", "APPROVED", "note", "E2E SEO approved"), Map.class
        );
        assertEquals("APPROVED", seoApproval.getBody().get("reviewStatus"));

        doAnswer(invocation -> {
            java.nio.file.Path output = invocation.getArgument(3);
            Files.write(output, new byte[] {0, 0, 0, 24, 102, 116, 121, 112});
            return null;
        }).when(videoRenderer).render(anyList(), isNull(), anyString(), any());
        ResponseEntity<Map> rendered = rest.postForEntity(
            "/api/asset-plans/" + assetPlanId + "/render", null, Map.class
        );
        assertEquals(HttpStatus.CREATED, rendered.getStatusCode());
        assertEquals("RENDERED", rendered.getBody().get("status"));
        UUID videoProjectId = UUID.fromString(rendered.getBody().get("id").toString());
        ResponseEntity<byte[]> renderedContent = rest.getForEntity(
            "/api/video-projects/" + videoProjectId + "/content", byte[].class
        );
        assertEquals(HttpStatus.OK, renderedContent.getStatusCode());
        assertTrue(renderedContent.getBody().length > 0);

        when(publishingYoutube.exchangeAuthorizationCode("test-code", "http://localhost/oauth/callback"))
            .thenReturn("refresh-token");
        when(publishingYoutube.refreshAccessToken("refresh-token")).thenReturn("access-token");
        when(publishingYoutube.uploadVideo(anyString(), anyString(), anyString(), anyList(),
            eq("PRIVATE"), any(Path.class))).thenReturn("e2e-published-001");
        doNothing().when(publishingYoutube).setThumbnail(anyString(), eq("e2e-published-001"), any(Path.class));
        ResponseEntity<Map> authorization = rest.postForEntity("/api/youtube/oauth/authorize", null, Map.class);
        assertEquals(HttpStatus.OK, authorization.getStatusCode());
        String authorizationUrl = authorization.getBody().get("authorizationUrl").toString();
        String state = authorizationUrl.substring(authorizationUrl.indexOf("state=") + 6);
        ResponseEntity<Map> connected = rest.getForEntity(
            "/api/youtube/oauth/callback?code=test-code&state=" + state, Map.class
        );
        assertEquals(HttpStatus.OK, connected.getStatusCode());
        assertEquals(true, connected.getBody().get("connected"));

        ResponseEntity<Map> uploaded = rest.postForEntity(
            "/api/youtube/video-projects/" + videoProjectId + "/upload",
            Map.of("metadataId", metadataId.toString(), "privacyStatus", "PRIVATE"), Map.class
        );
        assertEquals(HttpStatus.CREATED, uploaded.getStatusCode());
        assertEquals("UPLOADED", uploaded.getBody().get("status"));
        assertEquals("e2e-published-001", uploaded.getBody().get("youtubeVideoId"));

        LocalDate latestAnalyticsDate = LocalDate.now().minusDays(3);
        LocalDate analyticsStart = latestAnalyticsDate.minusDays(1);
        String analyticsJson = "{\"rows\":[[\"" + latestAnalyticsDate
            + "\",120,45.5,63.2,10,2,1,3,1]]}";
        when(analyticsClient.queryVideoReport(anyString(), eq("e2e-published-001"),
            eq(analyticsStart), eq(latestAnalyticsDate))).thenReturn(objectMapper.readTree(analyticsJson));
        ResponseEntity<List> analytics = rest.postForEntity(
            "/api/youtube/video-projects/" + videoProjectId + "/analytics/refresh?startDate="
                + analyticsStart + "&endDate=" + latestAnalyticsDate, null, List.class
        );
        assertEquals(HttpStatus.OK, analytics.getStatusCode());
        assertEquals(1, analytics.getBody().size());
        Map<?, ?> snapshot = (Map<?, ?>) analytics.getBody().getFirst();
        assertEquals(120, ((Number) snapshot.get("views")).longValue());
        assertEquals(10, ((Number) snapshot.get("likes")).longValue());
        verify(publishingYoutube, times(1)).uploadVideo(anyString(), anyString(), anyString(), anyList(),
            eq("PRIVATE"), any(Path.class));
        verify(publishingYoutube, times(1)).setThumbnail(anyString(), eq("e2e-published-001"), any(Path.class));
        verify(analyticsClient, times(1)).queryVideoReport(anyString(), eq("e2e-published-001"),
            eq(analyticsStart), eq(latestAnalyticsDate));

        verify(imageProvider, times(2)).generate(anyString(), anyString(), anyString());
        verify(videoRenderer, times(1)).render(anyList(), isNull(), eq("16:9"), any());

        ResponseEntity<List> generatedScripts = rest.getForEntity(
            "/api/opportunities/" + opportunityId + "/scripts", List.class
        );
        assertEquals(1, generatedScripts.getBody().size());

        ResponseEntity<List> noLongerPending = rest.getForEntity(
            "/api/channels/" + channelId + "/opportunities?status=PENDING", List.class
        );
        assertTrue(noLongerPending.getBody().isEmpty());

        ResponseEntity<List> repeatedAnalysis = rest.postForEntity(
            "/api/collection-runs/" + runId + "/analysis", null, List.class
        );
        assertTrue(repeatedAnalysis.getBody().isEmpty());

        ResponseEntity<List> repeatedScoring = rest.postForEntity(
            "/api/collection-runs/" + runId + "/topic-scores", null, List.class
        );
        assertTrue(repeatedScoring.getBody().isEmpty());

        ResponseEntity<List> repeatedOpportunities = rest.postForEntity(
            "/api/collection-runs/" + runId + "/opportunities?minScore=50", null, List.class
        );
        assertTrue(repeatedOpportunities.getBody().isEmpty());

        ResponseEntity<Map> secondApproval = rest.postForEntity(
            "/api/opportunities/" + opportunityId + "/review",
            Map.of("status", "REJECTED", "note", "Attempt to change an approved decision"),
            Map.class
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, secondApproval.getStatusCode());
        assertEquals("Opportunity has already been reviewed", secondApproval.getBody().get("message"));

        verify(youtube, times(1)).searchVideoIds("space telescope", "VN", "vi");
        verify(youtube, times(1)).getVideos(List.of("e2e-space-001"));
        verify(scriptProvider, times(1)).generate(any(), any(), any(), any(), any(), anyInt(), any());
    }

    private byte[] pngBytes() throws Exception {
        BufferedImage image = new BufferedImage(16, 9, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private UUID createChannel() {
        Map<String, Object> request = Map.ofEntries(
            Map.entry("name", "Vietnam Space Science"),
            Map.entry("niche", "Science"),
            Map.entry("description", "Vietnamese space and astronomy explainers"),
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
        OffsetDateTime publishedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(10);
        Map<String, Object> video = Map.of(
            "id", "e2e-space-001",
            "snippet", Map.of(
                "title", "How Space Telescopes Reveal Distant Galaxies",
                "description", "A science explainer about space telescopes and distant galaxies.",
                "channelTitle", "Astronomy Source",
                "publishedAt", publishedAt.toString(),
                "thumbnails", Map.of("high", Map.of("url", "https://img.example/e2e-space-001.jpg"))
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
