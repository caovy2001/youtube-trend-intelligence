package com.example.youtubetrend.video;

import com.example.youtubetrend.assets.model.AssetPlan;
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
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:video-production-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false",
    "app.media.storage-directory=./build/test-video-images","app.stock.storage-directory=./build/test-video-stock",
    "app.video.storage-directory=./build/test-video-output"
})
@AutoConfigureTestRestTemplate
class VideoProductionIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private AssetPlanRepository plans;
    @Autowired private GeneratedMediaRepository images;
    @Autowired private StockSelectionRepository stock;
    @Autowired private VideoProjectRepository projects;
    @MockitoBean private VideoRenderer renderer;

    @BeforeEach void resetData() throws Exception {
        projects.deleteAll();stock.deleteAll();images.deleteAll();plans.deleteAll();reset(renderer);
        for(String dir:List.of("./build/test-video-images","./build/test-video-stock","./build/test-video-output")){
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
