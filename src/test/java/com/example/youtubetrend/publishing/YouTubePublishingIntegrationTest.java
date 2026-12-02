package com.example.youtubetrend.publishing;

import com.example.youtubetrend.media.model.GeneratedMedia;
import com.example.youtubetrend.media.model.VideoPackaging;
import com.example.youtubetrend.media.repository.GeneratedMediaRepository;
import com.example.youtubetrend.media.repository.VideoPackagingRepository;
import com.example.youtubetrend.publishing.model.YouTubeCredential;
import com.example.youtubetrend.publishing.repository.*;
import com.example.youtubetrend.publishing.service.YouTubeApiClient;
import com.example.youtubetrend.publishing.service.YouTubeTokenCipher;
import com.example.youtubetrend.video.model.VideoProject;
import com.example.youtubetrend.video.repository.VideoProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:youtube-publishing-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false",
    "app.youtube.oauth.client-id=test-client","app.youtube.oauth.client-secret=test-secret",
    "app.youtube.oauth.redirect-uri=http://localhost:8080/api/youtube/oauth/callback",
    "app.youtube.oauth.encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
    "app.video.storage-directory=./build/test-youtube-video",
    "app.media.storage-directory=./build/test-youtube-media"
})
@AutoConfigureTestRestTemplate
class YouTubePublishingIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private YouTubeOAuthStateRepository states;
    @Autowired private YouTubeCredentialRepository credentials;
    @Autowired private YouTubePublicationRepository publications;
    @Autowired private VideoProjectRepository projects;
    @Autowired private VideoPackagingRepository metadata;
    @Autowired private GeneratedMediaRepository media;
    @Autowired private YouTubeTokenCipher cipher;
    @MockitoBean private YouTubeApiClient client;

    @BeforeEach void resetData() throws Exception {
        publications.deleteAll();credentials.deleteAll();states.deleteAll();metadata.deleteAll();media.deleteAll();projects.deleteAll();
        reset(client);
        for(String directory:List.of("./build/test-youtube-video","./build/test-youtube-media")){
            Path root=Path.of(directory).toAbsolutePath();
            if(Files.exists(root))try(var walk=Files.walk(root)){
                walk.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception ignored){}});
            }
        }
    }

    @Test void oauthUsesOneTimeStateAndStoresEncryptedRefreshToken(){
        ResponseEntity<Map> authorization=rest.postForEntity("/api/youtube/oauth/authorize",null,Map.class);
        assertEquals(HttpStatus.OK,authorization.getStatusCode());
        String url=authorization.getBody().get("authorizationUrl").toString();
        assertTrue(url.contains("access_type=offline"));
        String state=url.substring(url.indexOf("state=")+6);
        when(client.exchangeAuthorizationCode("oauth-code", "http://localhost:8080/api/youtube/oauth/callback")).thenReturn("refresh-secret");
        ResponseEntity<Map> callback=rest.getForEntity("/api/youtube/oauth/callback?code=oauth-code&state="+state,Map.class);
        assertEquals(HttpStatus.OK,callback.getStatusCode());
        assertEquals(1,credentials.count());
        assertNotEquals("refresh-secret",credentials.findAll().getFirst().getRefreshTokenEncrypted());
        assertEquals("refresh-secret",cipher.decrypt(credentials.findAll().getFirst().getRefreshTokenEncrypted()));
        assertEquals(HttpStatus.BAD_REQUEST,rest.getForEntity("/api/youtube/oauth/callback?code=again&state="+state,Map.class).getStatusCode());
    }

    @Test void uploadsApprovedVideoAndThumbnailAndIsIdempotent() throws Exception {
        UUID projectId=prepareApprovedProject();
        when(client.refreshAccessToken("refresh-secret")).thenReturn("access-token");
        when(client.uploadVideo(eq("access-token"),eq("Approved title"),anyString(),anyList(),eq("UNLISTED"),any(Path.class))).thenReturn("youtube-123");
        ResponseEntity<Map> response=rest.postForEntity("/api/youtube/video-projects/"+projectId+"/upload",
            Map.of("metadataId",metadata.findAll().getFirst().getId().toString(),"privacyStatus","UNLISTED"),Map.class);
        assertEquals(HttpStatus.CREATED,response.getStatusCode());
        assertEquals("UPLOADED",response.getBody().get("status"));
        assertEquals("https://www.youtube.com/watch?v=youtube-123",response.getBody().get("youtubeUrl"));
        verify(client).setThumbnail("access-token","youtube-123",Path.of("./build/test-youtube-media/thumbnail.png").toAbsolutePath().normalize());
        ResponseEntity<Map> second=rest.postForEntity("/api/youtube/video-projects/"+projectId+"/upload",
            Map.of("metadataId",metadata.findAll().getFirst().getId().toString(),"privacyStatus","UNLISTED"),Map.class);
        assertEquals(HttpStatus.CREATED,second.getStatusCode());
        verify(client,times(1)).uploadVideo(anyString(),anyString(),anyString(),anyList(),anyString(),any(Path.class));
    }

    @Test void rejectsUnapprovedMetadataAndRequiresExplicitPublicConfirmation() throws Exception {
        UUID projectId=prepareApprovedProject();
        VideoPackaging draft=metadata.save(new VideoPackaging(projects.findById(projectId).orElseThrow().getAssetPlanId(),2,
            "Draft title","Draft description","[]","[]","Pinned question","OPENAI","test"));
        ResponseEntity<Map> denied=rest.postForEntity("/api/youtube/video-projects/"+projectId+"/upload",
            Map.of("metadataId",draft.getId().toString(),"privacyStatus","PRIVATE"),Map.class);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,denied.getStatusCode());
        ResponseEntity<Map> publicDenied=rest.postForEntity("/api/youtube/video-projects/"+projectId+"/publish-public",
            Map.of("metadataId",draft.getId().toString(),"confirmPublic",false),Map.class);
        assertEquals(HttpStatus.BAD_REQUEST,publicDenied.getStatusCode());
        verifyNoInteractions(client);
    }

    @Test void retriesThumbnailAfterPartialUploadWithoutUploadingVideoTwice() throws Exception {
        UUID projectId = prepareApprovedProject();
        String metadataId = metadata.findAll().getFirst().getId().toString();
        when(client.refreshAccessToken("refresh-secret")).thenReturn("access-token");
        when(client.uploadVideo(eq("access-token"), eq("Approved title"), anyString(), anyList(),
            eq("UNLISTED"), any(Path.class))).thenReturn("youtube-retry-001");
        doThrow(new IllegalStateException("Thumbnail service temporarily unavailable"))
            .doNothing()
            .when(client).setThumbnail(eq("access-token"), eq("youtube-retry-001"), any(Path.class));

        ResponseEntity<Map> firstAttempt = rest.postForEntity(
            "/api/youtube/video-projects/" + projectId + "/upload",
            Map.of("metadataId", metadataId, "privacyStatus", "UNLISTED"), Map.class
        );
        assertEquals(HttpStatus.CREATED, firstAttempt.getStatusCode());
        assertEquals("FAILED", firstAttempt.getBody().get("status"));
        assertEquals("youtube-retry-001", firstAttempt.getBody().get("youtubeVideoId"));

        ResponseEntity<Map> retry = rest.postForEntity(
            "/api/youtube/video-projects/" + projectId + "/upload",
            Map.of("metadataId", metadataId, "privacyStatus", "UNLISTED"), Map.class
        );
        assertEquals(HttpStatus.CREATED, retry.getStatusCode());
        assertEquals("UPLOADED", retry.getBody().get("status"));
        assertEquals("youtube-retry-001", retry.getBody().get("youtubeVideoId"));

        verify(client, times(1)).uploadVideo(eq("access-token"), eq("Approved title"), anyString(),
            anyList(), eq("UNLISTED"), any(Path.class));
        verify(client, times(2)).setThumbnail(eq("access-token"), eq("youtube-retry-001"), any(Path.class));
    }

    private UUID prepareApprovedProject() throws Exception {
        Path videoDir=Path.of("./build/test-youtube-video/renders").toAbsolutePath();Files.createDirectories(videoDir);
        Files.write(videoDir.resolve("final.mp4"),new byte[]{1,2,3,4});
        Path mediaDir=Path.of("./build/test-youtube-media").toAbsolutePath();Files.createDirectories(mediaDir);
        Files.write(mediaDir.resolve("thumbnail.png"),new byte[]{1,2,3});
        VideoProject project=new VideoProject(UUID.randomUUID());project.markRendered("renders/final.mp4",120);
        projects.save(project);
        GeneratedMedia thumbnail=new GeneratedMedia(project.getAssetPlanId(),0,1,"thumbnail","thumbnail.png","image/png",3,"OPENAI","test","medium","1280x720");
        thumbnail.setMediaType("THUMBNAIL");thumbnail.review("APPROVED","Looks good");media.save(thumbnail);
        VideoPackaging seo=new VideoPackaging(project.getAssetPlanId(),1,"Approved title","Description","[\"tag one\",\"tag two\"]","[\"#topic\"]","Pinned question","OPENAI","test");
        seo.setThumbnailMediaId(thumbnail.getId());seo.review("APPROVED","Verified");metadata.save(seo);
        credentials.save(new YouTubeCredential(cipher.encrypt("refresh-secret")));
        return project.getId();
    }
}
