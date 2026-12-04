package com.example.youtubetrend.stock;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.stock.repository.StockSelectionRepository;
import com.example.youtubetrend.stock.service.StockDownloadProvider;
import com.example.youtubetrend.stock.service.StockDownloadResponse;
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
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:stock-ingestion-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false",
    "app.stock.storage-directory=./build/test-stock-media","app.stock.max-file-bytes=100"
})
@AutoConfigureTestRestTemplate
class StockMediaIngestionIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private AssetPlanRepository plans;
    @Autowired private StockSelectionRepository selections;
    @MockitoBean private StockVideoProvider videoProvider;
    @MockitoBean private StockDownloadProvider downloadProvider;

    @BeforeEach void resetData() throws Exception {
        selections.deleteAll(); plans.deleteAll(); reset(videoProvider,downloadProvider);
        Path root=Path.of("./build/test-stock-media").toAbsolutePath();
        if(Files.exists(root)) try(var paths=Files.walk(root)){paths.sorted(java.util.Comparator.reverseOrder()).forEach(p->{try{Files.deleteIfExists(p);}catch(Exception ignored){}});}
    }

    @Test void downloadsApprovedVideoAndStoresChecksumAndMetadata() throws Exception {
        var plan=savePlan();
        var file=new StockVideoFile(9,"hd","video/mp4",1280,720,"https://cdn.pixabay.com/video/sample.mp4");
        var candidate=new StockVideoCandidate(7,"https://pixabay.com/videos/sample-7/","https://cdn.pixabay.com/video/preview.jpg",
            10,1280,720,"Creator","https://pixabay.com/users/Creator-123/",List.of(file));
        when(videoProvider.getVideo(7)).thenReturn(candidate);
        var selected=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/items/1/stock-selections",
            Map.of("videoId",7,"fileId",9),Map.class);
        String id=selected.getBody().get("id").toString();
        ResponseEntity<Map> blocked=rest.postForEntity("/api/stock-selections/"+id+"/download",Map.of(),Map.class);
        assertEquals(HttpStatus.CONFLICT,blocked.getStatusCode());

        rest.postForEntity("/api/stock-selections/"+id+"/review",Map.of("status","APPROVED"),Map.class);
        byte[] content="small-mp4-payload".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        when(downloadProvider.download(anyString(),anyString())).thenReturn(new StockDownloadResponse(new ByteArrayInputStream(content),"video/mp4"));
        ResponseEntity<Map> downloaded=rest.postForEntity("/api/stock-selections/"+id+"/download",Map.of(),Map.class);
        assertEquals(HttpStatus.OK,downloaded.getStatusCode());
        assertEquals("DOWNLOADED",downloaded.getBody().get("status"));
        assertEquals((long)content.length,((Number)downloaded.getBody().get("byteSize")).longValue());
        assertEquals(64,downloaded.getBody().get("sha256").toString().length());
        assertEquals("video/mp4",downloaded.getBody().get("contentType"));
        verify(downloadProvider,times(1)).download(anyString(),anyString());
    }

    @Test void rejectsUnapprovedSelectionAndUntrustedDownloadHost() throws Exception {
        var plan=savePlan();
        var candidate=new StockVideoCandidate(8,"https://pixabay.com/videos/sample-8/","",10,1280,720,"Creator","",List.of(
            new StockVideoFile(10,"hd","video/mp4",1280,720,"https://attacker.example/video.mp4")));
        when(videoProvider.getVideo(8)).thenReturn(candidate);
        var selected=rest.postForEntity("/api/asset-plans/"+plan.getId()+"/items/1/stock-selections",
            Map.of("videoId",8,"fileId",10),Map.class);
        String id=selected.getBody().get("id").toString();
        ResponseEntity<Map> pending=rest.postForEntity("/api/stock-selections/"+id+"/download",Map.of(),Map.class);
        assertEquals(HttpStatus.CONFLICT,pending.getStatusCode());
        rest.postForEntity("/api/stock-selections/"+id+"/review",Map.of("status","APPROVED"),Map.class);
        ResponseEntity<Map> untrusted=rest.postForEntity("/api/stock-selections/"+id+"/download",Map.of(),Map.class);
        assertEquals(HttpStatus.BAD_REQUEST,untrusted.getStatusCode());
        verifyNoInteractions(downloadProvider);
    }

    private AssetPlan savePlan(){
        String json="""
        [{"sequence":1,"sectionHeading":"Scene","category":"B_ROLL","title":"Scene",
        "purpose":"Illustrate","description":"Footage","productionPrompt":"footage","timelineStartSeconds":0,
        "suggestedDurationSeconds":8,"aspectRatio":"16:9","suggestedProductionMethod":"STOCK",
        "rightsNotes":"Credit source","verificationNotes":[],"status":"DRAFT"}]
        """;
        return plans.save(new AssetPlan(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
            UUID.randomUUID(),1,VideoFormat.LONG_FORM,"16:9",json,"[]"));
    }
}
