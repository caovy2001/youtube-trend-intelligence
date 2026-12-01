package com.example.youtubetrend.script;

import com.example.youtubetrend.analysis.model.VideoAnalysis;
import com.example.youtubetrend.analysis.repository.VideoAnalysisRepository;
import com.example.youtubetrend.channel.model.*;
import com.example.youtubetrend.channel.repository.ChannelRepository;
import com.example.youtubetrend.collection.model.*;
import com.example.youtubetrend.collection.repository.*;
import com.example.youtubetrend.opportunity.model.*;
import com.example.youtubetrend.opportunity.repository.ContentOpportunityRepository;
import com.example.youtubetrend.scoring.model.TopicScore;
import com.example.youtubetrend.scoring.repository.TopicScoreRepository;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.repository.VideoScriptRepository;
import com.example.youtubetrend.script.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:script-generation-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.script.openai.api-key=test-key",
        "app.script.openai.model=gpt-test"
    }
)
@AutoConfigureTestRestTemplate
class ScriptGenerationIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ChannelRepository channels;
    @Autowired private CollectionRunRepository runs;
    @Autowired private CollectedVideoRepository videos;
    @Autowired private VideoAnalysisRepository analyses;
    @Autowired private TopicScoreRepository scores;
    @Autowired private ContentOpportunityRepository opportunities;
    @Autowired private VideoScriptRepository scripts;
    @MockitoBean private ScriptGenerationProvider provider;

    @BeforeEach
    void resetTestData() {
        scripts.deleteAll();
        reset(provider);
    }

    @Test
    void shouldBlockPendingAndRejectedOpportunities() {
        Fixture pending = fixture(Set.of(VideoFormat.LONG_FORM, VideoFormat.SHORTS));
        Fixture rejected = fixture(Set.of(VideoFormat.LONG_FORM, VideoFormat.SHORTS));
        rejected.opportunity().review(ReviewStatus.REJECTED, "Not suitable");
        opportunities.save(rejected.opportunity());

        assertEquals(HttpStatus.BAD_REQUEST, generate(pending.id(), "LONG_FORM", null).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, generate(rejected.id(), "LONG_FORM", null).getStatusCode());
        assertTrue(scripts.findAll().isEmpty());
        verifyNoInteractions(provider);
    }

    @Test
    void shouldGenerateBothFormatsAndPreserveImmutableVersions() {
        Fixture fixture = fixture(Set.of(VideoFormat.LONG_FORM, VideoFormat.SHORTS));
        fixture.opportunity().review(ReviewStatus.APPROVED, "Approved");
        opportunities.save(fixture.opportunity());
        when(provider.modelName()).thenReturn("gpt-test");
        when(provider.generate(any(), any(), any(), any(), any(), anyInt(), any()))
            .thenReturn(draft());

        ResponseEntity<Map> longForm1 = generate(fixture.id(), "LONG_FORM", null);
        assertEquals(HttpStatus.CREATED, longForm1.getStatusCode());
        assertEquals(480, longForm1.getBody().get("targetDurationSeconds"));
        assertEquals(1, longForm1.getBody().get("version"));
        assertEquals("OPENAI", longForm1.getBody().get("provider"));
        assertTrue(longForm1.getBody().get("evidenceNotice").toString().contains("transcript was not reviewed"));
        assertEquals(fixture.video().getVideoUrl(), longForm1.getBody().get("sourceVideoUrl"));
        UUID firstId = UUID.fromString(longForm1.getBody().get("id").toString());

        ResponseEntity<Map> longForm2 = generate(fixture.id(), "LONG_FORM", 600);
        assertEquals(HttpStatus.CREATED, longForm2.getStatusCode());
        assertEquals(2, longForm2.getBody().get("version"));
        assertEquals(600, longForm2.getBody().get("targetDurationSeconds"));

        ResponseEntity<Map> shorts = generate(fixture.id(), "SHORTS", null);
        assertEquals(HttpStatus.CREATED, shorts.getStatusCode());
        assertEquals(60, shorts.getBody().get("targetDurationSeconds"));
        assertEquals(1, shorts.getBody().get("version"));

        ResponseEntity<List> list = rest.getForEntity(
            "/api/opportunities/" + fixture.id() + "/scripts", List.class);
        assertEquals(HttpStatus.OK, list.getStatusCode());
        assertEquals(3, list.getBody().size());

        ResponseEntity<Map> get = rest.getForEntity("/api/scripts/" + firstId, Map.class);
        assertEquals(HttpStatus.OK, get.getStatusCode());
        assertEquals(1, get.getBody().get("version"));
        assertEquals("DRAFT", get.getBody().get("status"));
        assertEquals(fixture.analysis().getId().toString(), get.getBody().get("analysisId"));
        assertEquals(fixture.video().getId().toString(), get.getBody().get("collectedVideoId"));
        assertEquals(3, scripts.count());
        verify(provider, times(3)).generate(any(), any(), any(), any(), any(), anyInt(), any());
    }

    @Test
    void shouldRejectDisabledFormatsInvalidDurationsAndUnknownIds() {
        Fixture fixture = fixture(Set.of(VideoFormat.LONG_FORM));
        fixture.opportunity().review(ReviewStatus.APPROVED, "Approved");
        opportunities.save(fixture.opportunity());

        assertEquals(HttpStatus.BAD_REQUEST, generate(fixture.id(), "SHORTS", null).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, generate(fixture.id(), "LONG_FORM", 901).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, generate(UUID.randomUUID(), "LONG_FORM", null).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, generate(fixture.id(), "LONG_FORM", 300).getStatusCode());
        assertTrue(scripts.findAll().isEmpty());
        verifyNoInteractions(provider);
    }

    private ResponseEntity<Map> generate(UUID opportunityId, String format, Integer seconds) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("format", format);
        if (seconds != null) request.put("targetDurationSeconds", seconds);
        return rest.postForEntity("/api/opportunities/" + opportunityId + "/scripts", request, Map.class);
    }

    private GeneratedScript draft() {
        return new GeneratedScript("A useful draft", "What if this is possible?",
            List.of(new GeneratedScript.Section("Introduction", "Narration text",
                "Show supporting illustrative footage", "Next, let's explore.")),
            "Thanks for watching.", List.of("Verify the scientific claim before publication."));
    }

    private Fixture fixture(Set<VideoFormat> formats) {
        Channel channel = channels.save(new Channel("Science Channel", "Science", "Science explainers",
            18, 35, "English", "Global", 8, 15, Set.of("Space"), formats));
        CollectionRun run = new CollectionRun(channel.getId());
        run.finish(CollectionStatus.COMPLETED, 1, 1, 1, 1);
        run = runs.save(run);
        CollectedVideo video = videos.save(new CollectedVideo(channel.getId(), run.getId(),
            "script-" + UUID.randomUUID().toString().substring(0, 8), "Space discoveries",
            "Public metadata description", "Source Channel", OffsetDateTime.now(ZoneOffset.UTC).minusDays(3),
            "https://img.example/source.jpg", 10_000, 500, 40, 500, 1_000.0, 0.054, 70.0, "space"));
        VideoAnalysis analysis = analyses.save(new VideoAnalysis(channel.getId(), run.getId(),
            video.getId(), "Space discoveries", "Analysis summary", "Science audience",
            "Opening hook", "Explain the discovery", "Explainer", "Metadata only", "RULE_BASED"));
        TopicScore score = scores.save(new TopicScore(channel.getId(), analysis.getId(), video.getId(),
            70, 65, 55, 90, 85, 75.0, "Weighted heuristic"));
        ContentOpportunity opportunity = opportunities.save(new ContentOpportunity(channel.getId(),
            run.getId(), analysis.getId(), score.getId(), video.getId(), analysis.getTopic(),
            "Validate demand and originality", analysis.getHook(), analysis.getContentAngle(), 75.0));
        return new Fixture(opportunity, analysis, video);
    }

    private record Fixture(ContentOpportunity opportunity, VideoAnalysis analysis, CollectedVideo video) {
        UUID id() { return opportunity.getId(); }
    }
}
