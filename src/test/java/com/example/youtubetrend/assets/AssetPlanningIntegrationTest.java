package com.example.youtubetrend.assets;

import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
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

import java.util.UUID;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:asset-planning-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
    }
)
@AutoConfigureTestRestTemplate
class AssetPlanningIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private VideoScriptRepository scripts;
    @Autowired private AssetPlanRepository plans;

    @BeforeEach
    void resetData() {
        plans.deleteAll();
        scripts.deleteAll();
    }

    @Test
    void shouldCreateOrderedPlanVersionsAndRetrieveThem() {
        VideoScript script = saveScript(VideoFormat.LONG_FORM, 600);
        ResponseEntity<Map> first = rest.postForEntity(
            "/api/scripts/" + script.getId() + "/asset-plans", null, Map.class);

        assertEquals(HttpStatus.CREATED, first.getStatusCode());
        Map<?, ?> body = first.getBody();
        assertNotNull(body);
        assertEquals("16:9", body.get("aspectRatio"));
        assertEquals(1, body.get("version"));
        assertEquals("DRAFT", body.get("status"));
        assertTrue(body.get("mediaNotice").toString().contains("No image, video, audio"));
        List<?> assets = (List<?>) body.get("assets");
        assertEquals(2, assets.size());
        Map<?, ?> firstAsset = (Map<?, ?>) assets.get(0);
        Map<?, ?> secondAsset = (Map<?, ?>) assets.get(1);
        assertEquals(1, firstAsset.get("sequence"));
        assertEquals("DIAGRAM", firstAsset.get("category"));
        assertEquals("SCREEN_RECORDING", secondAsset.get("category"));
        assertEquals(0, firstAsset.get("timelineStartSeconds"));
        assertEquals(300, secondAsset.get("timelineStartSeconds"));
        UUID firstPlanId = UUID.fromString(body.get("id").toString());

        ResponseEntity<Map> second = rest.postForEntity(
            "/api/scripts/" + script.getId() + "/asset-plans", null, Map.class);
        assertEquals(HttpStatus.CREATED, second.getStatusCode());
        assertEquals(2, second.getBody().get("version"));

        ResponseEntity<List> list = rest.getForEntity(
            "/api/scripts/" + script.getId() + "/asset-plans", List.class);
        assertEquals(HttpStatus.OK, list.getStatusCode());
        assertEquals(2, list.getBody().size());

        ResponseEntity<Map> detail = rest.getForEntity(
            "/api/asset-plans/" + firstPlanId, Map.class);
        assertEquals(HttpStatus.OK, detail.getStatusCode());
        assertEquals(1, detail.getBody().get("version"));
        assertEquals(script.getId().toString(), detail.getBody().get("scriptId"));
        assertEquals(2, plans.count());
    }

    @Test
    void shouldUseVerticalAspectRatioForShortsAndRejectUnknownScripts() {
        VideoScript shorts = saveScript(VideoFormat.SHORTS, 60);
        ResponseEntity<Map> plan = rest.postForEntity(
            "/api/scripts/" + shorts.getId() + "/asset-plans", null, Map.class);
        assertEquals(HttpStatus.CREATED, plan.getStatusCode());
        assertEquals("9:16", plan.getBody().get("aspectRatio"));
        List<?> assets = (List<?>) plan.getBody().get("assets");
        assertEquals("9:16", ((Map<?, ?>) assets.get(0)).get("aspectRatio"));

        ResponseEntity<Map> unknown = rest.postForEntity(
            "/api/scripts/" + UUID.randomUUID() + "/asset-plans", null, Map.class);
        assertEquals(HttpStatus.BAD_REQUEST, unknown.getStatusCode());
        assertEquals("Script not found", unknown.getBody().get("message"));
    }

    private VideoScript saveScript(VideoFormat format, int duration) {
        UUID opportunityId = UUID.randomUUID();
        return scripts.save(new VideoScript(opportunityId, UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), format, 1, duration, "Test script", "Opening hook",
            """
            [
              {"heading":"Research overview","narration":"Explain the evidence","visualNotes":"Show a simple diagram of the process","transition":"Next"},
              {"heading":"Product walkthrough","narration":"Explain the interface","visualNotes":"Record the software screen and app interface","transition":"Finally"}
            ]
            """,
            "Closing line", "[\"Verify the source data before publication.\"]",
            "OPENAI", "gpt-test"));
    }
}
