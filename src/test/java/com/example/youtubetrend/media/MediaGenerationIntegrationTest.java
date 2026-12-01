package com.example.youtubetrend.media;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.media.repository.GeneratedMediaRepository;
import com.example.youtubetrend.media.service.GeneratedImage;
import com.example.youtubetrend.media.service.ImageGenerationProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:media-generation-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.flyway.enabled=false",
    "app.media.storage-directory=${java.io.tmpdir}/youtube-trend-media-qa"
})
@AutoConfigureTestRestTemplate
class MediaGenerationIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private AssetPlanRepository plans;
    @Autowired private GeneratedMediaRepository media;
    @MockitoBean private ImageGenerationProvider provider;

    @BeforeEach
    void resetData() {
        media.deleteAll();
        plans.deleteAll();
        when(provider.modelName()).thenReturn("gpt-image-test");
    }

    @Test
    void shouldGeneratePersistAndRetrieveImageWithoutOverwritingEarlierVersions() {
        AssetPlan plan = savePlan("STILL_IMAGE");
        byte[] image = new byte[]{1, 2, 3, 4};
        when(provider.generate(anyString(), eq("1536x1024"), eq("medium")))
            .thenReturn(new GeneratedImage(image, "image/png"));

        ResponseEntity<Map> first = rest.postForEntity(
            "/api/asset-plans/" + plan.getId() + "/items/1/generations", null, Map.class);
        assertEquals(HttpStatus.CREATED, first.getStatusCode());
        assertEquals(1, first.getBody().get("version"));
        assertEquals("DRAFT_REQUIRES_HUMAN_REVIEW", first.getBody().get("reviewStatus"));
        String firstId = first.getBody().get("id").toString();

        ResponseEntity<byte[]> content = rest.getForEntity(
            "/api/generated-media/" + firstId + "/content", byte[].class);
        assertEquals(HttpStatus.OK, content.getStatusCode());
        assertArrayEquals(image, content.getBody());\n\n        ResponseEntity<Map> approved = rest.postForEntity(\n            "/api/generated-media/" + firstId + "/review",\n            Map.of("status", "APPROVED", "note", "Visual matches the script brief"), Map.class);\n        assertEquals(HttpStatus.OK, approved.getStatusCode());\n        assertEquals("APPROVED", approved.getBody().get("reviewStatus"));\n        ResponseEntity<Map> duplicateReview = rest.postForEntity(\n            "/api/generated-media/" + firstId + "/review",\n            Map.of("status", "REJECTED", "note", "Changed my mind"), Map.class);\n        assertEquals(HttpStatus.BAD_REQUEST, duplicateReview.getStatusCode());

        ResponseEntity<Map> second = rest.postForEntity(
            "/api/asset-plans/" + plan.getId() + "/items/1/generations", null, Map.class);
        assertEquals(HttpStatus.CREATED, second.getStatusCode());
        assertEquals(2, second.getBody().get("version"));
        assertNotEquals(firstId, second.getBody().get("id").toString());

        ResponseEntity<java.util.List> list = rest.getForEntity(
            "/api/asset-plans/" + plan.getId() + "/generations", java.util.List.class);
        assertEquals(2, list.getBody().size());
        verify(provider, times(2)).generate(anyString(), eq("1536x1024"), eq("medium"));
    }

    @Test
    void shouldRejectUnsupportedAssetCategoriesWithoutCallingProvider() {
        AssetPlan plan = savePlan("B_ROLL");
        ResponseEntity<Map> response = rest.postForEntity(
            "/api/asset-plans/" + plan.getId() + "/items/1/generations", null, Map.class);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().get("message").toString().contains("not supported"));
        verifyNoInteractions(provider);
    }

    private AssetPlan savePlan(String category) {
        String json = """
            [{
              "sequence":1,"sectionHeading":"Opening","category":"%s","title":"Opening visual",
              "purpose":"Illustrate the idea","description":"A clear visual","productionPrompt":"A simple original visual",
              "timelineStartSeconds":0,"suggestedDurationSeconds":5,"aspectRatio":"16:9",
              "suggestedProductionMethod":"GENERATED","rightsNotes":"Use original material",
              "verificationNotes":[],"status":"DRAFT"
            }]
            """.formatted(category);
        return plans.save(new AssetPlan(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), 1, VideoFormat.LONG_FORM, "16:9", json, "[]"));
    }
}
