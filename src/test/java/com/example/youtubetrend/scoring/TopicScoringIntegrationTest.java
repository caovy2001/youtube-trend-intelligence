package com.example.youtubetrend.scoring;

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
        "spring.datasource.url=jdbc:h2:mem:topic-scoring-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
    }
)
@AutoConfigureTestRestTemplate
class TopicScoringIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ChannelRepository channels;
    @Autowired private CollectionRunRepository runs;
    @Autowired private CollectedVideoRepository videos;
    @Autowired private VideoAnalysisRepository analyses;
    @Autowired private TopicScoreRepository scores;

    @Test
    void shouldScoreEveryAnalysisPersistWeightedComponentsAndSkipExistingScores() {
        Channel channel = createChannel(Set.of("Space", "Physics"));
        CollectionRun run = createRun(channel.getId());
        addAnalyzedVideo(channel.getId(), run.getId(), "scoring-video-1",
            "Space exploration", "Science audience", "Physics explained");
        addAnalyzedVideo(channel.getId(), run.getId(), "scoring-video-2",
            "Ocean discoveries", "General audience", "Deep sea stories");

        String url = "/api/collection-runs/" + run.getId() + "/topic-scores";
        ResponseEntity<List> response = rest.postForEntity(url, null, List.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2, response.getBody().size());

        List<TopicScore> saved = scores.findByChannelIdOrderByTotalScoreDesc(channel.getId());
        assertEquals(2, saved.size());
        for (TopicScore score : saved) {
            assertTrue(score.getDemandScore() >= 0 && score.getDemandScore() <= 100);
            assertTrue(score.getVelocityScore() >= 0 && score.getVelocityScore() <= 100);
            assertTrue(score.getEngagementScore() >= 0 && score.getEngagementScore() <= 100);
            assertTrue(score.getChannelFitScore() >= 0 && score.getChannelFitScore() <= 100);
            assertTrue(score.getFreshnessScore() >= 0 && score.getFreshnessScore() <= 100);
            double expected = score.getDemandScore() * 0.20
                + score.getVelocityScore() * 0.25
                + score.getEngagementScore() * 0.15
                + score.getChannelFitScore() * 0.25
                + score.getFreshnessScore() * 0.15;
            assertEquals(expected, score.getTotalScore(), 0.000001);
            assertTrue(score.getDetails().contains("Not a forecast"));
        }

        TopicScore matching = saved.stream()
            .filter(score -> score.getCollectedVideoId().equals(
                videos.findByCollectionRunIdOrderByOpportunityScoreDesc(run.getId()).stream()\n                    .filter(video -> video.getYoutubeVideoId().equals("scoring-video-1"))\n                    .findFirst().orElseThrow().getId()))
            .findFirst().orElseThrow();
        assertEquals(100.0, matching.getChannelFitScore(), 0.000001);

        ResponseEntity<List> repeated = rest.postForEntity(url, null, List.class);
        assertEquals(HttpStatus.OK, repeated.getStatusCode());
        assertNotNull(repeated.getBody());
        assertTrue(repeated.getBody().isEmpty());
        assertEquals(2, scores.findByChannelIdOrderByTotalScoreDesc(channel.getId()).size());
    }

    @Test
    void shouldReturnEmptyListWhenRunHasNoAnalyses() {
        Channel channel = createChannel(Set.of());
        CollectionRun run = createRun(channel.getId());

        ResponseEntity<List> response = rest.postForEntity(
            "/api/collection-runs/" + run.getId() + "/topic-scores", null, List.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
        assertTrue(scores.findByChannelIdOrderByTotalScoreDesc(channel.getId()).isEmpty());
    }

    private Channel createChannel(Set<String> pillars) {
        return channels.save(new Channel(
            "Science Channel", "Science", "Science explainers",
            18, 35, "English", "Global", 8, 15,
            pillars, Set.of(VideoFormat.LONG_FORM, VideoFormat.SHORTS)
        ));
    }

    private CollectionRun createRun(UUID channelId) {
        CollectionRun run = new CollectionRun(channelId);
        run.finish(CollectionStatus.COMPLETED, 1, 1, 2, 2);
        return runs.save(run);
    }

    private void addAnalyzedVideo(UUID channelId, UUID runId, String videoId,
                                  String topic, String audienceFit, String contentAngle) {
        CollectedVideo video = videos.save(new CollectedVideo(
            channelId, runId, videoId, topic, "Public metadata description",
            "Source Channel", OffsetDateTime.now(ZoneOffset.UTC).minusDays(7),
            "https://img.example/" + videoId + ".jpg", 25_000, 1_500, 80,
            600, 3_500.0, 0.0632, 42.5, "science"
        ));
        analyses.save(new VideoAnalysis(
            channelId, runId, video.getId(), topic, "Analysis summary",
            audienceFit, "Opening hook", contentAngle, "Explainer",
            "Metadata only", "RULE_BASED"
        ));
    }
}
