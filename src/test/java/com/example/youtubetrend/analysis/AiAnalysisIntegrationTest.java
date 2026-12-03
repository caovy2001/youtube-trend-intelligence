package com.example.youtubetrend.analysis;

import com.example.youtubetrend.analysis.repository.VideoAnalysisRepository;
import com.example.youtubetrend.analysis.service.AnalysisDraft;
import com.example.youtubetrend.analysis.service.VideoAnalysisProvider;
import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.channel.repository.ChannelRepository;
import com.example.youtubetrend.collection.model.CollectedVideo;
import com.example.youtubetrend.collection.model.CollectionRun;
import com.example.youtubetrend.collection.model.CollectionStatus;
import com.example.youtubetrend.collection.repository.CollectedVideoRepository;
import com.example.youtubetrend.collection.repository.CollectionRunRepository;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:analysis-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
    }
)
@AutoConfigureTestRestTemplate
class AiAnalysisIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ChannelRepository channels;
    @Autowired private CollectionRunRepository runs;
    @Autowired private CollectedVideoRepository videos;
    @Autowired private VideoAnalysisRepository analyses;
    @MockitoBean private VideoAnalysisProvider provider;

    @Test
    void shouldAnalyzeAndPersistEveryVideoInRunAndSkipAlreadyAnalyzedVideos() {
        Channel channel = createChannel();
        CollectionRun run = createRun(channel.getId());
        addVideo(channel.getId(), run.getId(), "analysis-video-1", "Black Holes Explained");
        addVideo(channel.getId(), run.getId(), "analysis-video-2", "How Stars Are Born");
        when(provider.analyze(any(), any())).thenReturn(new AnalysisDraft(
            "Space science", "An analysis based on public video metadata.",
            "Potential fit for the science audience.", "What can this reveal?",
            "Explain the topic through the channel pillars.", "LONG_FORM"
        ));

        String url = "/api/collection-runs/" + run.getId() + "/analysis";
        ResponseEntity<List> response = rest.postForEntity(url, null, List.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2, response.getBody().size());
        assertEquals(2, analyses.findByCollectionRunIdOrderByCreatedAtDesc(run.getId()).size());

        Map<?, ?> saved = (Map<?, ?>) response.getBody().getFirst();
        assertNotNull(saved.get("id"));
        assertNotNull(saved.get("collectedVideoId"));
        assertNotNull(saved.get("topic"));
        assertNotNull(saved.get("summary"));
        assertTrue(saved.get("audienceFit").toString().contains("science"));
        assertNotNull(saved.get("hook"));
        assertNotNull(saved.get("contentAngle"));
        assertEquals("OPENAI", saved.get("analysisProvider"));
        assertTrue(saved.get("evidenceJson").toString().contains("No transcript analysis was performed"));

        ResponseEntity<List> listed = rest.getForEntity(url, List.class);
        assertEquals(HttpStatus.OK, listed.getStatusCode());
        assertEquals(2, listed.getBody().size());

        ResponseEntity<List> repeated = rest.postForEntity(url, null, List.class);
        assertEquals(HttpStatus.OK, repeated.getStatusCode());
        assertNotNull(repeated.getBody());
        assertTrue(repeated.getBody().isEmpty());
        assertEquals(2, analyses.findByCollectionRunIdOrderByCreatedAtDesc(run.getId()).size());
    }

    @Test
    void shouldAnalyzeOnlyTheTop25VideosByOpportunityScore() {
        Channel channel = createChannel();
        CollectionRun run = createRun(channel.getId());
        CollectedVideo lowestRanked = null;
        for (int score = 1; score <= 26; score++) {
            CollectedVideo video = addVideo(channel.getId(), run.getId(),
                "top-25-video-" + score, "Video with opportunity score " + score, score);
            if (score == 1) lowestRanked = video;
        }
        when(provider.analyze(any(), any())).thenReturn(new AnalysisDraft(
            "Technology", "An analysis based on public video metadata.",
            "Potential fit for the target audience.", "Why does this matter?",
            "Explain the topic through the channel pillars.", "LONG_FORM"
        ));

        String url = "/api/collection-runs/" + run.getId() + "/analysis";
        ResponseEntity<List> response = rest.postForEntity(url, null, List.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(25, response.getBody().size());
        assertEquals(25, analyses.findByCollectionRunIdOrderByCreatedAtDesc(run.getId()).size());
        assertTrue(lowestRanked != null);
        assertTrue(analyses.findByCollectedVideoId(lowestRanked.getId()).isEmpty());
        verify(provider, times(25)).analyze(any(), any());
    }

    @Test
    void shouldAnalyzeAtMostThreeVideosAtTheSameTime() throws Exception {
        Channel channel = createChannel();
        CollectionRun run = createRun(channel.getId());
        for (int i = 1; i <= 5; i++) {
            addVideo(channel.getId(), run.getId(), "parallel-analysis-" + i, "Parallel video " + i, 100 - i);
        }

        CountDownLatch firstThreeStarted = new CountDownLatch(3);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maxActive = new AtomicInteger();
        AnalysisDraft draft = new AnalysisDraft(
            "Technology", "Summary", "Audience fit", "Hook", "Content angle", "LONG_FORM"
        );
        doAnswer(invocation -> {
            int current = active.incrementAndGet();
            maxActive.accumulateAndGet(current, Math::max);
            firstThreeStarted.countDown();
            try {
                assertTrue(firstThreeStarted.await(5, TimeUnit.SECONDS),
                    "Three video analyses should start concurrently");
                return draft;
            } finally {
                active.decrementAndGet();
            }
        }).when(provider).analyze(any(), any());

        ResponseEntity<List> response = rest.postForEntity(
            "/api/collection-runs/" + run.getId() + "/analysis", null, List.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(5, response.getBody().size());
        assertEquals(3, maxActive.get(), "The worker pool should run exactly three analyses concurrently");
        assertEquals(5, analyses.findByCollectionRunIdOrderByCreatedAtDesc(run.getId()).size());
    }
    @Test
    void shouldPreserveSuccessfulAnalysesWhenLaterOpenAiRequestFailsAndResumeOnRetry() {
        Channel channel = createChannel();
        CollectionRun run = createRun(channel.getId());
        addVideo(channel.getId(), run.getId(), "partial-analysis-1", "First video");
        addVideo(channel.getId(), run.getId(), "partial-analysis-2", "Second video");
        AnalysisDraft draft = new AnalysisDraft(
            "Space science", "Summary", "Potential audience fit", "A hook",
            "Content angle", "LONG_FORM"
        );
        when(provider.analyze(any(), any()))
            .thenReturn(draft)
            .thenThrow(new IllegalStateException("Temporary OpenAI failure"));

        String url = "/api/collection-runs/" + run.getId() + "/analysis";
        ResponseEntity<String> failed = rest.postForEntity(url, null, String.class);

        assertFalse(failed.getStatusCode().is2xxSuccessful(), "A provider failure must not be reported as a successful analysis");
        assertEquals(1, analyses.findByCollectionRunIdOrderByCreatedAtDesc(run.getId()).size());

        doReturn(draft).when(provider).analyze(any(), any());
        ResponseEntity<List> retried = rest.postForEntity(url, null, List.class);

        assertEquals(HttpStatus.OK, retried.getStatusCode());
        assertNotNull(retried.getBody());
        assertEquals(1, retried.getBody().size());
        assertEquals(2, analyses.findByCollectionRunIdOrderByCreatedAtDesc(run.getId()).size());
    }

    @Test
    void shouldReturnAnEmptyListWhenRunHasNoCollectedVideos() {
        Channel channel = createChannel();
        CollectionRun run = createRun(channel.getId());
        String url = "/api/collection-runs/" + run.getId() + "/analysis";

        ResponseEntity<List> response = rest.postForEntity(url, null, List.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
        assertTrue(analyses.findByCollectionRunIdOrderByCreatedAtDesc(run.getId()).isEmpty());
    }

    @Test
    void shouldReturnBadRequestForUnknownCollectionRun() {
        UUID unknownRunId = UUID.randomUUID();
        ResponseEntity<Map> response = rest.postForEntity(
            "/api/collection-runs/" + unknownRunId + "/analysis", null, Map.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Collection run not found", response.getBody().get("message"));
    }

    private Channel createChannel() {
        return channels.save(new Channel(
            "Science Channel", "Science", "Clear science explainers",
            18, 35, "English", "Global", 8, 15,
            Set.of("Space", "Physics"), Set.of(VideoFormat.LONG_FORM, VideoFormat.SHORTS)
        ));
    }

    private CollectionRun createRun(UUID channelId) {
        CollectionRun run = new CollectionRun(channelId);
        run.finish(CollectionStatus.COMPLETED, 1, 1, 2, 2);
        return runs.save(run);
    }

    private CollectedVideo addVideo(UUID channelId, UUID runId, String videoId, String title) {
        return addVideo(channelId, runId, videoId, title, 42.5);
    }

    private CollectedVideo addVideo(UUID channelId, UUID runId, String videoId, String title, double score) {
        return videos.save(new CollectedVideo(
            channelId, runId, videoId, title, "Public metadata description for " + title,
            "Source Channel", OffsetDateTime.now(ZoneOffset.UTC).minusDays(7),
            "https://img.example/" + videoId + ".jpg", 25_000, 1_500, 80,
            600, 3_500.0, 0.0632, score, "science"
        ));
    }
}
