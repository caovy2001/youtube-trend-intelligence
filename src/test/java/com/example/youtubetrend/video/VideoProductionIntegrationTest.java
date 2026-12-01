package com.example.youtubetrend.video;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.creator.model.CreatorMedia;
import com.example.youtubetrend.creator.repository.CreatorMediaRepository;
import com.example.youtubetrend.creator.repository.CreatorVoiceoverSelectionRepository;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.media.model.GeneratedMedia;
import com.example.youtubetrend.media.repository.GeneratedMediaRepository;
import com.example.youtubetrend.stock.repository.StockSelectionRepository;
import com.example.youtubetrend.video.repository.VideoProjectRepository;
import com.example.youtubetrend.video.service.VideoClip;
import com.example.youtubetrend.video.service.VideoRenderer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.mockito.ArgumentCaptor;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:video-production-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false",
    "app.media.storage-directory=./build/test-video-images","app.stock.storage-directory=./build/test-video-stock",
    "app.video.storage-directory=./build/test-video-output","app.creator-media.storage-directory=./build/test-creator-media"
})
@AutoConfigureTestRestTemplate
class VideoProductionIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private AssetPlanRepository plans;
    @Autowired private GeneratedMediaRepository images;
    @Autowired private StockSelectionRepository stock;
    @Autowired private VideoProjectRepository projects;
    @Autowired private CreatorMediaRepository creatorMedia;
    @Autowired private CreatorVoiceoverSelectionRepository voiceoverSelections;
    @MockitoBean private VideoRenderer renderer;

    @BeforeEach void resetData() throws Exception {
        voiceoverSelections.deleteAll();projects.deleteAll();creatorMedia.deleteAll();stock.deleteAll();images.deleteAll();plans.deleteAll();reset(renderer);
        for(String dir:List.of("./build/test-video-images","./build/test-video-stock","./build/test-video-output","./build/test-creator-media")){
            Path root=Path.of(dir).toAbsolutePath();if(Files.exists(root))try(var walk=Files.walk(root)){
                walk.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception ignored){}});
            }
        }
    }

    @Test void rendersOnlyApprovedAssetsAndReturnsDownloadableMp4() throws Exception {
        AssetPlan plan=savePlan();
        Path imageDir=Path.of("./build/test-video-images").toAbsolutePath();Files.createDirectories(imageDir);
        Files.write(imageDir.resolve("approved.png"),new byte[]{1,2,3});
        images.save(new GeneratedMedia(plan.getId(),1,1,"test","approved.png","image/png",3,"OPENAI","test","medium","1536x1024"));
        var record=images.findByAssetPlanIdOrderByCreatedAtDesc(plan.getId()).getFirst();
        record.review("APPROVED","Looks good");
        images.save(record);
        doAnswer(inv->{Path output=inv.getArgument(3);Files.write(output,new byte[]{1,2,3,4});return null;})
            .when(renderer).render(anyList(),isNull(),anyString(),any());
        ResponseEntity<Map> response=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/render",null,Map.class);
        assertEquals(HttpStatus.CREATED,response.getStatusCode());
        assertEquals("RENDERED",response.getBody().get("status"));
        String id=response.getBody().get("id").toString();
        ResponseEntity<byte[]> content=rest.getForEntity("/api/video-projects/"+id+"/content",byte[].class);
        assertEquals(HttpStatus.OK,content.getStatusCode());assertArrayEquals(new byte[]{1,2,3,4},content.getBody());
        verify(renderer).render(argThat(list->list.size()==1&&list.getFirst().sequence()==1),isNull(),eq("16:9"),any());
    }

    @Test void rejectsUnapprovedVisualAndDoesNotInvokeRenderer() {
        AssetPlan plan=savePlan();
        images.save(new GeneratedMedia(plan.getId(),1,1,"test","missing.png","image/png",3,"OPENAI","test","medium","1536x1024"));
        ResponseEntity<Map> response=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/render",null,Map.class);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,response.getStatusCode());
        verifyNoInteractions(renderer);
    }


    @Test void rendersApprovedCreatorVideoAndExplicitlySelectedVoiceover() throws Exception {
        String json = """
        [
          {"sequence":1,"sectionHeading":"Footage","category":"VIDEO_CLIP","title":"Creator clip",
           "purpose":"Show product","description":"Video footage","productionPrompt":"Record app",
           "timelineStartSeconds":0,"suggestedDurationSeconds":6,"aspectRatio":"16:9",
           "suggestedProductionMethod":"CREATOR_UPLOAD","rightsNotes":"Creator-owned","verificationNotes":[],"status":"DRAFT"},
          {"sequence":2,"sectionHeading":"Narration","category":"AUDIO","title":"Voiceover",
           "purpose":"Narrate","description":"Voice track","productionPrompt":"Record narration",
           "timelineStartSeconds":0,"suggestedDurationSeconds":6,"aspectRatio":"16:9",
           "suggestedProductionMethod":"CREATOR_UPLOAD","rightsNotes":"Creator-owned","verificationNotes":[],"status":"DRAFT"}
        ]
        """;
        AssetPlan plan = plans.save(new AssetPlan(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
            UUID.randomUUID(),1,VideoFormat.LONG_FORM,"16:9",json,"[]"));
        Path root=Path.of("./build/test-creator-media").toAbsolutePath().normalize();
        Files.createDirectories(root.resolve("1"));
        Path video=root.resolve("1/creator.mp4");Files.write(video,new byte[]{1,2,3});
        Path audio=root.resolve("2/voice.mp3");Files.createDirectories(audio.getParent());Files.write(audio,new byte[]{4,5,6});
        CreatorMedia videoMedia=new CreatorMedia(plan.getId(),1,"VIDEO_CLIP","creator.mp4","video/mp4",3,
            "a".repeat(64),"1/creator.mp4");
        videoMedia.review("APPROVED","Verified");
        creatorMedia.save(videoMedia);
        CreatorMedia audioMedia=new CreatorMedia(plan.getId(),2,"AUDIO","voice.mp3","audio/mpeg",3,
            "b".repeat(64),"2/voice.mp3");
        audioMedia.review("APPROVED","Verified");
        creatorMedia.save(audioMedia);

        ResponseEntity<Map> selected=rest.postForEntity(
            "/api/asset-plans/"+plan.getId()+"/voiceover/"+audioMedia.getId()+"/select",null,Map.class);
        assertEquals(HttpStatus.OK,selected.getStatusCode());
        assertEquals(1,voiceoverSelections.findAll().size());
        String projectId=selected.getBody().get("id").toString();
        ResponseEntity<List> audit=rest.getForEntity(
            "/api/video-projects/"+projectId+"/voiceover-selections",List.class);
        assertEquals(HttpStatus.OK,audit.getStatusCode());
        assertEquals(1,audit.getBody().size());

        doAnswer(inv->{Path output=inv.getArgument(3);Files.write(output,new byte[]{7,8,9});return null;})
            .when(renderer).render(anyList(),any(),anyString(),any());
        ResponseEntity<Map> rendered=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/render",null,Map.class);
        assertEquals(HttpStatus.CREATED,rendered.getStatusCode());
        ArgumentCaptor<List> clipsCaptor=ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<Path> audioCaptor=ArgumentCaptor.forClass(Path.class);
        verify(renderer).render(clipsCaptor.capture(),audioCaptor.capture(),eq("16:9"),any());
        assertEquals(audio,audioCaptor.getValue());
        List<VideoClip> renderedClips=clipsCaptor.getValue();
        assertEquals(1,renderedClips.size());
        assertTrue(renderedClips.getFirst().video());
        assertEquals(video,renderedClips.getFirst().source());
    }

    private AssetPlan savePlan(){
        String json="""
        [{"sequence":1,"sectionHeading":"Opening","category":"STILL_IMAGE","title":"Opening",
        "purpose":"Illustrate","description":"A visual","productionPrompt":"Visual","timelineStartSeconds":0,
        "suggestedDurationSeconds":5,"aspectRatio":"16:9","suggestedProductionMethod":"GENERATED",
        "rightsNotes":"Original","verificationNotes":[],"status":"DRAFT"}]
        """;
        return plans.save(new AssetPlan(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),1,
            VideoFormat.LONG_FORM,"16:9",json,"[]"));
    }
}
