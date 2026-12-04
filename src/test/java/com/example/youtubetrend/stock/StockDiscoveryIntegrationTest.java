package com.example.youtubetrend.stock;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.stock.repository.StockSelectionRepository;
import com.example.youtubetrend.stock.service.StockVideoCandidate;
import com.example.youtubetrend.stock.service.StockVideoFile;
import com.example.youtubetrend.stock.service.StockVideoProvider;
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
    "spring.datasource.url=jdbc:h2:mem:stock-broll-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false"
})
@AutoConfigureTestRestTemplate
class StockDiscoveryIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private AssetPlanRepository plans;
    @Autowired private StockSelectionRepository selections;
    @MockitoBean private StockVideoProvider provider;

    @BeforeEach void resetData(){selections.deleteAll();plans.deleteAll();reset(provider);}

    @Test void shouldSearchSelectAndReviewPixabayVideoWithAttribution(){
        AssetPlan plan=savePlan("B_ROLL");
        StockVideoFile file=new StockVideoFile(51,"hd","video/mp4",1920,1080,"https://videos.example/file.mp4");
        StockVideoCandidate candidate=new StockVideoCandidate(42,"https://pixabay.com/videos/robot-42/",
            "https://images.example/preview.jpg",18,1920,1080,"Creator","https://pixabay.com/users/Creator-123/",List.of(file));
        when(provider.search(anyString(),anyString(),anyString(),anyInt(),anyInt())).thenReturn(List.of(candidate));
        when(provider.getVideo(42)).thenReturn(candidate);

        ResponseEntity<List> search=rest.getForEntity("/api/asset-plans/"+plan.getId()
            +"/items/1/stock-videos?query=space%20documentary&orientation=landscape&size=medium&page=1&perPage=10",List.class);
        assertEquals(HttpStatus.OK,search.getStatusCode());
        assertEquals(1,search.getBody().size());

        ResponseEntity<Map> selected=rest.postForEntity("/api/asset-plans/"+plan.getId()
            +"/items/1/stock-selections",Map.of("videoId",42,"fileId",51),Map.class);
        assertEquals(HttpStatus.CREATED,selected.getStatusCode());
        assertEquals("PENDING",selected.getBody().get("reviewStatus"));
        assertTrue(selected.getBody().get("attribution").toString().contains("Creator"));
        assertEquals("PIXABAY", selected.getBody().get("provider"));
        assertEquals("https://pixabay.com/videos/robot-42/",selected.getBody().get("sourceUrl"));
        String id=selected.getBody().get("id").toString();

        ResponseEntity<Map> approved=rest.postForEntity("/api/stock-selections/"+id+"/review",
            Map.of("status","APPROVED","note","Fits the scene"),Map.class);
        assertEquals(HttpStatus.OK,approved.getStatusCode());
        assertEquals("APPROVED",approved.getBody().get("reviewStatus"));
        ResponseEntity<Map> duplicate=rest.postForEntity("/api/stock-selections/"+id+"/review",
            Map.of("status","REJECTED"),Map.class);
        assertEquals(HttpStatus.BAD_REQUEST,duplicate.getStatusCode());
        assertEquals(1,selections.count());
    }

    @Test void shouldRejectSearchForNonBrollItems(){
        AssetPlan plan=savePlan("STILL_IMAGE");
        ResponseEntity<Map> response=rest.getForEntity("/api/asset-plans/"+plan.getId()
            +"/items/1/stock-videos?query=space",Map.class);
        assertEquals(HttpStatus.BAD_REQUEST,response.getStatusCode());
        verifyNoInteractions(provider);
    }

    private AssetPlan savePlan(String category){
        String json="""
        [{"sequence":1,"sectionHeading":"Scene","category":"%s","title":"Space documentary",
        "purpose":"Illustrate space","description":"Space footage","productionPrompt":"space documentary",
        "timelineStartSeconds":0,"suggestedDurationSeconds":8,"aspectRatio":"16:9",
        "suggestedProductionMethod":"STOCK","rightsNotes":"Credit source","verificationNotes":[],"status":"DRAFT"}]
        """.formatted(category);
        return plans.save(new AssetPlan(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
            UUID.randomUUID(),1,VideoFormat.LONG_FORM,"16:9",json,"[]"));
    }
}
