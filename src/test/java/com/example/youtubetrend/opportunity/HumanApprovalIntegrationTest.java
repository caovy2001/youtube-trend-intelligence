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
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:human-approval-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
    }
)
@AutoConfigureTestRestTemplate
class HumanApprovalIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ChannelRepository channels;
    @Autowired private CollectionRunRepository runs;
    @Autowired private CollectedVideoRepository videos;
    @Autowired private VideoAnalysisRepository analyses;
    @Autowired private TopicScoreRepository scores;
    @Autowired private ContentOpportunityRepository opportunities;

    @Test
    void shouldPersistRejectionAndPreventReviewingAnAlreadyReviewedOpportunity() {
        ContentOpportunity rejected = createOpportunity("approval-rejected");
        ResponseEntity<Map> rejection = review(rejected.getId(), "REJECTED", "Insufficient originality");

        assertEquals(HttpStatus.OK, rejection.getStatusCode());
        assertNotNull(rejection.getBody());
        assertEquals("REJECTED", rejection.getBody().get("reviewStatus"));
        assertEquals("Insufficient originality", rejection.getBody().get("reviewNote"));
        assertNotNull(rejection.getBody().get("reviewedAt"));
        assertEquals(ReviewStatus.REJECTED,
            opportunities.findById(rejected.getId()).orElseThrow().getReviewStatus());

        ContentOpportunity approved = createOpportunity("approval-approved");
        ResponseEntity<Map> firstReview = review(approved.getId(), "APPROVED", "Ready for production");
        assertEquals(HttpStatus.OK, firstReview.getStatusCode());

        ResponseEntity<Map> secondReview = review(approved.getId(), "REJECTED", "Changed decision");
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, secondReview.getStatusCode());
        assertEquals("Opportunity has already been reviewed", secondReview.getBody().get("message"));
        assertEquals(ReviewStatus.APPROVED,
            opportunities.findById(approved.getId()).orElseThrow().getReviewStatus());
    }

    @Test
    void shouldRejectPendingAsAReviewDecisionAndReturnErrorForUnknownOpportunity() {
        ContentOpportunity opportunity = createOpportunity("approval-invalid-status");

        ResponseEntity<Map> pending = review(opportunity.getId(), "PENDING", "Not a final decision");
        assertEquals(HttpStatus.BAD_REQUEST, pending.getStatusCode());
        assertEquals("Review status must be APPROVED or REJECTED", pending.getBody().get("message"));

        ResponseEntity<Map> unknown = review(UUID.randomUUID(), "APPROVED", "Unknown opportunity");
        assertEquals(HttpStatus.BAD_REQUEST, unknown.getStatusCode());
        assertEquals("Opportunity not found", unknown.getBody().get("message"));

        assertEquals(ReviewStatus.PENDING,
            opportunities.findById(opportunity.getId()).orElseThrow().getReviewStatus());
    }

    private ResponseEntity<Map> review(UUID id, String status, String note) {
        return rest.postForEntity(
            "/api/opportunities/" + id + "/review",
            Map.of("status", status, "note", note),
            Map.class
        );
    }

    private ContentOpportunity createOpportunity(String videoId) {
        Channel channel = channels.save(new Channel(
            "Science Channel", "Science", "Science explainers",
            18, 35, "English", "Global", 8, 15,
            Set.of("Space"), Set.of(VideoFormat.LONG_FORM)
        ));
        CollectionRun run = new CollectionRun(channel.getId());
        run.finish(CollectionStatus.COMPLETED, 1, 1, 1, 1);
        run = runs.save(run);

        CollectedVideo video = videos.save(new CollectedVideo(
            channel.getId(), run.getId(), videoId, "Space discoveries",
            "Public metadata description", "Source Channel",
            OffsetDateTime.now(ZoneOffset.UTC).minusDays(3),
            "https://img.example/" + videoId + ".jpg", 10_000, 500, 40,
            500, 1_000.0, 0.054, 70.0, "space"
        ));
        VideoAnalysis analysis = analyses.save(new VideoAnalysis(
            channel.getId(), run.getId(), video.getId(), "Space discoveries",
            "Analysis summary", "Science audience", "Opening hook",
            "Explain the discovery", "Explainer", "Metadata only", "RULE_BASED"
        ));
        TopicScore score = scores.save(new TopicScore(
            channel.getId(), analysis.getId(), video.getId(),
            70, 65, 55, 90, 85, 75.0, "Weighted heuristic"
        ));
        return opportunities.save(new ContentOpportunity(
            channel.getId(), run.getId(), analysis.getId(), score.getId(),
            video.getId(), analysis.getTopic(), "Validate demand and originality",
            analysis.getHook(), analysis.getContentAngle(), score.getTotalScore()
        ));
    }
}
