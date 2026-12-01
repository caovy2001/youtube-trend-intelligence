package com.example.youtubetrend.publishing;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.publishing.model.YouTubeAnalyticsSnapshot;
import com.example.youtubetrend.publishing.model.YouTubeFeedbackReport;
import com.example.youtubetrend.publishing.repository.YouTubeAnalyticsSnapshotRepository;
import com.example.youtubetrend.publishing.repository.YouTubeFeedbackReportRepository;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.repository.VideoScriptRepository;
import com.example.youtubetrend.video.model.VideoProject;
import com.example.youtubetrend.video.repository.VideoProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.*;
import java.time.LocalDate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:youtube-feedback-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false"
})
@AutoConfigureTestRestTemplate
class YouTubeFeedbackIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private AssetPlanRepository plans;
    @Autowired private VideoScriptRepository scripts;
    @Autowired private VideoProjectRepository projects;
    @Autowired private YouTubeAnalyticsSnapshotRepository snapshots;
    @Autowired private YouTubeFeedbackReportRepository reports;
    private VideoProject project;

    @BeforeEach void setUp() {
        reports.deleteAll();snapshots.deleteAll();projects.deleteAll();plans.deleteAll();scripts.deleteAll();
        UUID channelId=UUID.randomUUID(),opportunityId=UUID.randomUUID(),videoId=UUID.randomUUID();
        VideoScript script=scripts.save(new VideoScript(opportunityId,channelId,UUID.randomUUID(),videoId,
            VideoFormat.LONG_FORM,1,100,"Test title","Hook","[]","Closing","[]","openai","gpt-4.1-mini"));
        AssetPlan plan=plans.save(new AssetPlan(script.getId(),channelId,opportunityId,videoId,1,
            VideoFormat.LONG_FORM,"16:9","[]","[]"));
        project=projects.save(new VideoProject(plan.getId()));
    }

    @Test void generatesPersistsAndReturnsEvidenceBasedFeedback() throws Exception {
        LocalDate end=LocalDate.now().minusDays(3);
        for(int day=13;day>=0;day--) {
            LocalDate date=end.minusDays(day);
            boolean recent=day<7;
            snapshots.save(new YouTubeAnalyticsSnapshot(project.getId(),"youtube-video",date,
                recent?150:100,recent?90:35,recent?45:20,recent?10:2,recent?5:1,recent?5:1,
                recent?4:2,recent?1:1));
        }

        ResponseEntity<String> generated=rest.postForEntity(
            "/api/youtube/video-projects/"+project.getId()+"/feedback",null,String.class);
        assertEquals(HttpStatus.OK,generated.getStatusCode());
        String body=generated.getBody();
        assertTrue(body.contains("\"status\":\"READY\""));
        assertTrue(body.contains("\"viewsChangePercent\""),body);
        assertTrue(body.contains("VIEW_MOMENTUM"));
        assertTrue(body.contains("CTR_DATA_LIMITATION"));
        assertTrue(body.contains("plannedDurationSeconds"));

        ResponseEntity<String> latest=rest.getForEntity(
            "/api/youtube/video-projects/"+project.getId()+"/feedback",String.class);
        assertEquals(HttpStatus.OK,latest.getStatusCode());
        assertTrue(latest.getBody().contains("\"reportVersion\":1"));

        ResponseEntity<String> history=rest.getForEntity(
            "/api/youtube/video-projects/"+project.getId()+"/feedback/history",String.class);
        assertEquals(HttpStatus.OK,history.getStatusCode());
        assertTrue(history.getBody().contains("\"reportVersion\":1"));
        assertEquals(1,reports.countByVideoProjectId(project.getId()));
    }

    @Test void marksReportsInsufficientWhenComparisonWindowsHaveTooFewDays() {
        LocalDate end=LocalDate.now().minusDays(3);
        snapshots.save(new YouTubeAnalyticsSnapshot(project.getId(),"youtube-video",end.minusDays(1),20,5,15,1,0,0,0,0));
        snapshots.save(new YouTubeAnalyticsSnapshot(project.getId(),"youtube-video",end,25,7,17,1,0,0,0,0));
        ResponseEntity<String> generated=rest.postForEntity(
            "/api/youtube/video-projects/"+project.getId()+"/feedback",null,String.class);
        assertEquals(HttpStatus.OK,generated.getStatusCode());
        assertTrue(generated.getBody().contains("\"status\":\"INSUFFICIENT_DATA\""));
        assertTrue(generated.getBody().contains("COLLECT_MORE_DATA"),generated.getBody());
    }

    @Test void rejectsFeedbackGenerationWithoutAnalyticsSnapshots() {
        ResponseEntity<String> generated=rest.postForEntity(
            "/api/youtube/video-projects/"+project.getId()+"/feedback",null,String.class);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,generated.getStatusCode());
    }
}
