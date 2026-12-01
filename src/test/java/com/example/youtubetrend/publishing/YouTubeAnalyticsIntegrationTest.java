package com.example.youtubetrend.publishing;

import com.example.youtubetrend.publishing.model.*;
import com.example.youtubetrend.publishing.repository.*;
import com.example.youtubetrend.publishing.service.*;
import com.example.youtubetrend.video.model.VideoProject;
import com.example.youtubetrend.video.repository.VideoProjectRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:youtube-analytics-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false",
    "app.youtube.oauth.encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureTestRestTemplate
class YouTubeAnalyticsIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private YouTubePublicationRepository publications;
    @Autowired private YouTubeCredentialRepository credentials;
    @Autowired private YouTubeAnalyticsSnapshotRepository snapshots;
    @Autowired private VideoProjectRepository projects;
    @Autowired private YouTubeTokenCipher cipher;
    @Autowired private ObjectMapper mapper;
    @MockitoBean private YouTubeApiClient youtube;
    @MockitoBean private YouTubeAnalyticsApiClient analytics;

    @BeforeEach void clean() {
        snapshots.deleteAll();publications.deleteAll();credentials.deleteAll();projects.deleteAll();
        reset(youtube,analytics);
    }

    @Test void refreshPersistsDailyMetricsAndGetReturnsHistory() throws Exception {
        VideoProject project=projects.save(new VideoProject(UUID.randomUUID()));
        YouTubePublication publication=new YouTubePublication(project.getId(),UUID.randomUUID(),"UNLISTED");
        publication.videoUploaded("video-123");publication.uploaded("video-123");publications.save(publication);
        credentials.save(new YouTubeCredential(cipher.encrypt("refresh-secret")));
        LocalDate date=LocalDate.now().minusDays(5);
        when(youtube.refreshAccessToken("refresh-secret")).thenReturn("access-token");
        when(analytics.queryVideoReport(eq("access-token"),eq("video-123"),any(),any()))
            .thenReturn(mapper.readTree("{\"rows\":[[\""+date+"\",120,450.5,135.25,12,3,2,4,1]]}"));

        ResponseEntity<List> refreshed=rest.postForEntity("/api/youtube/video-projects/"+project.getId()
            +"/analytics/refresh?startDate="+date+"&endDate="+date,null,List.class);
        assertEquals(HttpStatus.OK,refreshed.getStatusCode());
        assertEquals(1,snapshots.count());
        assertEquals(120L,snapshots.findAll().getFirst().getViews());
        assertEquals(135.25,snapshots.findAll().getFirst().getAverageViewDurationSeconds());

        ResponseEntity<List> history=rest.getForEntity("/api/youtube/video-projects/"+project.getId()+"/analytics",List.class);
        assertEquals(HttpStatus.OK,history.getStatusCode());
        assertEquals(1,history.getBody().size());
        verify(analytics,times(1)).queryVideoReport("access-token","video-123",date,date);
    }

    @Test void rejectsAnalyticsForUnpublishedProject() {
        VideoProject project=projects.save(new VideoProject(UUID.randomUUID()));
        ResponseEntity<Map> response=rest.postForEntity("/api/youtube/video-projects/"+project.getId()
            +"/analytics/refresh?startDate="+LocalDate.now().minusDays(10)+"&endDate="+LocalDate.now().minusDays(5),null,Map.class);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,response.getStatusCode());
        verifyNoInteractions(analytics);
    }

    @Test void rejectsDateRangeThatIncludesUnprocessedDays() {
        VideoProject project=projects.save(new VideoProject(UUID.randomUUID()));
        YouTubePublication publication=new YouTubePublication(project.getId(),UUID.randomUUID(),"UNLISTED");
        publication.videoUploaded("video-123");publication.uploaded("video-123");publications.save(publication);
        ResponseEntity<Map> response=rest.postForEntity("/api/youtube/video-projects/"+project.getId()
            +"/analytics/refresh?startDate="+LocalDate.now().minusDays(5)+"&endDate="+LocalDate.now(),null,Map.class);
        assertEquals(HttpStatus.BAD_REQUEST,response.getStatusCode());
        verifyNoInteractions(analytics);
    }
}
