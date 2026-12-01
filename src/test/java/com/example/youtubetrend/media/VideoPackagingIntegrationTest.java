package com.example.youtubetrend.media;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.media.repository.GeneratedMediaRepository;
import com.example.youtubetrend.media.repository.VideoPackagingRepository;
import com.example.youtubetrend.media.service.GeneratedSeoMetadata;
import com.example.youtubetrend.media.service.SeoGenerationProvider;
import com.example.youtubetrend.media.service.ImageGenerationProvider;
import com.example.youtubetrend.media.service.GeneratedImage;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.repository.VideoScriptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:youtube-packaging-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false",
    "app.media.storage-directory=./build/test-packaging-media"
})
@AutoConfigureTestRestTemplate
class VideoPackagingIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private AssetPlanRepository plans;
    @Autowired private VideoScriptRepository scripts;
    @Autowired private GeneratedMediaRepository media;
    @Autowired private VideoPackagingRepository packaging;
    @MockitoBean private SeoGenerationProvider provider;
    @MockitoBean private ImageGenerationProvider imageProvider;

    @BeforeEach void resetData(){
        packaging.deleteAll();media.deleteAll();plans.deleteAll();scripts.deleteAll();reset(provider);
        when(provider.modelName()).thenReturn("gpt-seo-test");
        when(provider.generate(any())).thenReturn(new GeneratedSeoMetadata("How AI Changes Work",
            "A practical look at how AI changes everyday work.",List.of("AI tools","work automation","AI productivity"),
            List.of("#AI","#Productivity","#Technology"),"Which AI task would you automate first?"));
    }

    @Test void generatesVersionedSeoAndRequiresHumanApproval(){
        AssetPlan plan=savePlan();
        ResponseEntity<Map> created=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/seo",null,Map.class);
        assertEquals(HttpStatus.CREATED,created.getStatusCode());
        assertEquals("PENDING",created.getBody().get("reviewStatus"));
        assertEquals("How AI Changes Work",created.getBody().get("title"));
        assertEquals(3,((List<?>)created.getBody().get("tags")).size());
        String id=created.getBody().get("id").toString();
        ResponseEntity<Map> approved=rest.postForEntity("/api/video-packaging/"+id+"/review",
            Map.of("status","APPROVED","note","Reviewed for accuracy"),Map.class);
        assertEquals(HttpStatus.OK,approved.getStatusCode());
        assertEquals("APPROVED",approved.getBody().get("reviewStatus"));
        ResponseEntity<Map> duplicate=rest.postForEntity("/api/video-packaging/"+id+"/review",
            Map.of("status","REJECTED"),Map.class);
        assertEquals(HttpStatus.BAD_REQUEST,duplicate.getStatusCode());
        verify(provider).generate(any());
    }

    @Test void createsNewMetadataVersionWithoutOverwritingPreviousDrafts(){
        AssetPlan plan=savePlan();
        var first=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/seo",null,Map.class);
        var second=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/seo",null,Map.class);
        assertEquals(1,first.getBody().get("version"));
        assertEquals(2,second.getBody().get("version"));
        assertNotEquals(first.getBody().get("id"),second.getBody().get("id"));
    }


    @Test void generatesReviewableYoutubeThumbnailAt1280By720() throws Exception {
        AssetPlan plan=savePlan();
        BufferedImage source=new BufferedImage(1536,1024,BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();ImageIO.write(source,"png",bytes);
        when(imageProvider.modelName()).thenReturn("gpt-image-test");
        when(imageProvider.generate(anyString(),eq("1536x1024"),eq("medium")))
            .thenReturn(new GeneratedImage(bytes.toByteArray(),"image/png"));
        ResponseEntity<Map> response=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/thumbnail",
            Map.of("prompt","A striking visual about AI productivity"),Map.class);
        assertEquals(HttpStatus.CREATED,response.getStatusCode());
        assertEquals("THUMBNAIL",response.getBody().get("mediaType"));
        assertEquals("PENDING",response.getBody().get("reviewStatus"));
        String mediaId=response.getBody().get("id").toString();
        ResponseEntity<byte[]> content=rest.getForEntity("/api/generated-media/"+mediaId+"/content",byte[].class);
        BufferedImage thumbnail=ImageIO.read(new java.io.ByteArrayInputStream(content.getBody()));
        assertEquals(1280,thumbnail.getWidth());assertEquals(720,thumbnail.getHeight());
    }

    private AssetPlan savePlan(){
        UUID scriptId=UUID.randomUUID();
        scripts.save(new VideoScript(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
            VideoFormat.LONG_FORM,1,600,"How AI Changes Work","What if AI could give you back an hour?",
            "[]","Try one tool this week.","[]","OPENAI","gpt-test"));
        var script=scripts.findAll().getFirst();
        AssetPlan plan=plans.save(new AssetPlan(script.getId(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
            1,VideoFormat.LONG_FORM,"16:9","[]","[]"));
        return plan;
    }
}
