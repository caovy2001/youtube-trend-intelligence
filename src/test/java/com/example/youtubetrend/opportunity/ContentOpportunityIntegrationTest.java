package com.example.youtubetrend.opportunity;

import com.example.youtubetrend.analysis.model.VideoAnalysis;
import com.example.youtubetrend.analysis.repository.VideoAnalysisRepository;
import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.channel.repository.ChannelRepository;
import com.example.youtubetrend.collection.model.CollectedVideo;
import com.example.youtubetrend.collection.model.CollectionRun;
import com.example.youtubetrend.collection.model.CollectionStatus;
import com.example.youtubetrend.collection.repository.CollectedVideoRepository;
import com.example.youtubetrend.collection.repository.CollectionRunRepository;
import com.example.youtubetrend.opportunity.model.ContentOpportunity;
import com.example.youtubetrend.opportunity.model.ReviewStatus;
import com.example.youtubetrend.opportunity.repository.ContentOpportunityRepository;
import com.example.youtubetrend.scoring.model.TopicScore;
import com.example.youtubetrend.scoring.repository.TopicScoreRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:content-opportunity-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
    }
)
@AutoConfigureTestRestTemplate
class ContentOpportunityIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ChannelRepository channels;
    @Autowired private CollectionRunRepository runs;
    @Autowired private CollectedVideoRepository videos;
    @Autowired private VideoAnalysisRepository analyses;
    @Autowired private TopicScoreRepository scores;
    @Autowired private ContentOpportunityRepository opportunities;

    @Test
    void shouldGenerateOnlyQualifiedOpportunitiesPersistThemAndAllowReview() {
        Channel channel = createChannel();
        CollectionRun run = createRun(channel.getId());
        CollectedVideo qualified = addAnalyzedAndScoredVideo(channel.getId(), run.getId(),
            "opportunity-qualified", "Space discoveries", 82.5);
        addAnalyzedAndScoredVideo(channel.getId(), run.getId(),
            "opportunity-below-threshold", "Low demand topic", 42.0);

        String generateUrl = "/api/collection-runs/" + run.getId() + "/opportunities?minScore=60";
        ResponseEntity<List> generated = rest.postForEntity(generateUrl, null, List.class);

        assertEquals(HttpStatus.OK, generated.getStatusCode());
        assertNotNull(generated.getBody());
        assertEquals(1, generated.getBody().size());
        assertEquals(1, opportunities.findByCollectionRunIdOrderByScoreDesc(run.getId()).size());

        Map<?, ?> created = (Map<?, ?>) generated.getBody().getFirst();
        assertEquals("Space discoveries", created.get("title"));
        assertEquals(82.5, ((Number) created.get("score")).doubleValue(), 0.000001);
        assertEquals("PENDING", created.get("reviewStatus"));
        assertNotNull(created.get("analysisId"));
        assertNotNull(created.get("topicScoreId"));
        assertEquals(qualified.getId().toString(), created.get("collectedVideoId"));

        ResponseEntity<List> repeated = rest.postForEntity(generateUrl, null, List.class);
        assertEquals(HttpStatus.OK, repeated.getStatusCode());
        assertNotNull(repeated.getBody());
        assertTrue(repeated.getBody().isEmpty());
        assertEquals(1, opportunities.findByCollectionRunIdOrderByScoreDesc(run.getId()).size());

        String channelUrl = "/api/channels/" + channel.getId() + "/opportunities";
        ResponseEntity<List> channelList = rest.getForEntity(channelUrl, List.class);
        assertEquals(1, channelList.getBody().size());

        ResponseEntity<List> pending = rest.getForEntity(channelUrl + "?status=PENDING", List.class);
        assertEquals(1, pending.getBody().size());

        UUID opportunityId = UUID.fromString(created.get("id").toString());
        ResponseEntity<Map> reviewed = rest.postForEntity(
            "/api/opportunities/" + opportunityId + "/review",
            Map.of("status", "APPROVED", "note", "Validated for production"),
            Map.class
        );
        assertEquals(HttpStatus.OK, reviewed.getStatusCode());
        assertNotNull(reviewed.getBody());
        assertEquals("APPROVED", reviewed.getBody().get("reviewStatus"));
        assertEquals("Validated for production", reviewed.getBody().get("reviewNote"));
        assertNotNull(reviewed.getBody().get("reviewedAt"));

        ResponseEntity<List> approved = rest.getForEntity(channelUrl + "?status=APPROVED", List.class);
        assertEquals(1, approved.getBody().size());
        ResponseEntity<List> pendingAfterReview = rest.getForEntity(channelUrl + "?status=PENDING", List.class);
        assertTrue(pendingAfterReview.getBody().isEmpty());
    }

    @Test
    void shouldPersistOpportunityWhenAiHookAndAngleExceedOneThousandCharacters() {
        Channel channel = createChannel();
        CollectionRun run = createRun(channel.getId());
        String longHook = "Hook ".repeat(300);
        String longAngle = "Angle ".repeat(300);
        CollectedVideo video = addLongTextAnalyzedAndScoredVideo(
            channel.getId(), run.getId(), "opportunity-long-ai-text",
            "Long AI response topic", 88.0, longHook, longAngle
        );

        ResponseEntity<List> response = rest.postForEntity(
            "/api/collection-runs/" + run.getId() + "/opportunities?minScore=60",
            null, List.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        Map<?, ?> created = (Map<?, ?>) response.getBody().getFirst();
        assertEquals(longHook, created.get("suggestedHook"));
        assertEquals(longAngle, created.get("suggestedAngle"));
        assertEquals(video.getId().toString(), created.get("collectedVideoId"));
    }

    @Test
    void shouldReturnNoOpportunitiesWhenNoScoreMeetsMinimum() {
        Channel channel = createChannel();
        CollectionRun run = createRun(channel.getId());
        addAnalyzedAndScoredVideo(channel.getId(), run.getId(),
            "opportunity-low-score", "Low score topic", 35.0);

        ResponseEntity<List> response = rest.postForEntity(
            "/api/collection-runs/" + run.getId() + "/opportunities?minScore=60",
            null, List.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
        assertTrue(opportunities.findByCollectionRunIdOrderByScoreDesc(run.getId()).isEmpty());
    }

    private Channel createChannel() {
        return channels.save(new Channel(
            "Science Channel", "Science", "Science explainers",
            18, 35, "English", "Global", 8, 15,
            Set.of("Space"), Set.of(VideoFormat.LONG_FORM, VideoFormat.SHORTS)
        ));
    }

    private CollectionRun createRun(UUID channelId) {
        CollectionRun run = new CollectionRun(channelId);
        run.finish(CollectionStatus.COMPLETED, 1, 1, 2, 2);
        return runs.save(run);
    }

    private CollectedVideo addLongTextAnalyzedAndScoredVideo(
        UUID channelId, UUID runId, String videoId, String topic, double totalScore,
        String hook, String angle
    ) {
        CollectedVideo video = videos.save(new CollectedVideo(
            channelId, runId, videoId, topic, "Public metadata description",
            "Source Channel", OffsetDateTime.now(ZoneOffset.UTC).minusDays(7),
            "https://img.example/" + videoId + ".jpg", 25_000, 1_500, 80,
            600, 3_500.0, 0.0632, 42.5, "science"
        ));
        VideoAnalysis analysis = analyses.save(new VideoAnalysis(
            channelId, runId, video.getId(), topic, "Analysis summary",
            "Science audience", hook, angle, "Explainer", "Metadata only", "RULE_BASED"
        ));
        scores.save(new TopicScore(
            channelId, analysis.getId(), video.getId(),
            80, 75, 65, 90, 85, totalScore,
            "Weighted heuristic for integration test"
        ));
        return video;
    }

    private CollectedVideo addAnalyzedAndScoredVideo(UUID channelId, UUID runId,
                                                      String videoId, String topic, double totalScore) {
        CollectedVideo video = videos.save(new CollectedVideo(
            channelId, runId, videoId, topic, "Public metadata description",
            "Source Channel", OffsetDateTime.now(ZoneOffset.UTC).minusDays(7),
            "https://img.example/" + videoId + ".jpg", 25_000, 1_500, 80,
            600, 3_500.0, 0.0632, 42.5, "science"
        ));
        VideoAnalysis analysis = analyses.save(new VideoAnalysis(
            channelId, runId, video.getId(), topic, "Analysis summary",
            "Science audience", "A compelling opening hook", "Explain the discovery",
            "Explainer", "Metadata only", "RULE_BASED"
        ));
        scores.save(new TopicScore(
            channelId, analysis.getId(), video.getId(),
            80, 75, 65, 90, 85, totalScore,
            "Weighted heuristic for integration test"
        ));
        return video;
    }
}
