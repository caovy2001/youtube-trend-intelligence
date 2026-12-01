package com.example.youtubetrend.assets;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.repository.VideoScriptRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    @Autowired private ObjectMapper mapper;

    @BeforeEach
    void resetData() {
        plans.deleteAll();
        scripts.deleteAll();
    }

    @Test
    void shouldCreateOrderedPlanVersionsAndRetrieveThem() throws Exception {
        VideoScript script = saveScript(VideoFormat.LONG_FORM, 600);
        ResponseEntity<JsonNode> first = rest.postForEntity(
            "/api/scripts/" + script.getId() + "/asset-plans", null, JsonNode.class);

        assertEquals(HttpStatus.CREATED, first.getStatusCode());
        JsonNode body = first.getBody();
        assertNotNull(body);
        assertEquals("16:9", body.path("aspectRatio").asText());
        assertEquals(1, body.path("version").asInt());
        assertEquals("DRAFT", body.path("status").asText());
        assertTrue(body.path("mediaNotice").asText().contains("No image, video, audio"));
        assertEquals(2, body.path("assets").size());
        assertEquals(1, body.path("assets").get(0).path("sequence").asInt());
        assertEquals("DIAGRAM", body.path("assets").get(0).path("category").asText());
        assertEquals("SCREEN_RECORDING", body.path("assets").get(1).path("category").asText());
        assertEquals(0, body.path("assets").get(0).path("timelineStartSeconds").asInt());
        assertEquals(300, body.path("assets").get(1).path("timelineStartSeconds").asInt());
        UUID firstPlanId = UUID.fromString(body.path("id").asText());

        ResponseEntity<JsonNode> second = rest.postForEntity(
            "/api/scripts/" + script.getId() + "/asset-plans", null, JsonNode.class);
        assertEquals(HttpStatus.CREATED, second.getStatusCode());
        assertEquals(2, second.getBody().path("version").asInt());

        ResponseEntity<JsonNode> list = rest.getForEntity(
            "/api/scripts/" + script.getId() + "/asset-plans", JsonNode.class);
        assertEquals(HttpStatus.OK, list.getStatusCode());
        assertEquals(2, list.getBody().size());

        ResponseEntity<JsonNode> detail = rest.getForEntity(
            "/api/asset-plans/" + firstPlanId, JsonNode.class);
        assertEquals(HttpStatus.OK, detail.getStatusCode());
        assertEquals(1, detail.getBody().path("version").asInt());
        assertEquals(script.getId().toString(), detail.getBody().path("scriptId").asText());
        assertEquals(2, plans.count());
    }

    @Test
    void shouldUseVerticalAspectRatioForShortsAndRejectUnknownScripts() {
        VideoScript shorts = saveScript(VideoFormat.SHORTS, 60);
        ResponseEntity<JsonNode> plan = rest.postForEntity(
            "/api/scripts/" + shorts.getId() + "/asset-plans", null, JsonNode.class);
        assertEquals(HttpStatus.CREATED, plan.getStatusCode());
        assertEquals("9:16", plan.getBody().path("aspectRatio").asText());
        assertEquals("9:16", plan.getBody().path("assets").get(0).path("aspectRatio").asText());

        ResponseEntity<JsonNode> unknown = rest.postForEntity(
            "/api/scripts/" + UUID.randomUUID() + "/asset-plans", null, JsonNode.class);
        assertEquals(HttpStatus.BAD_REQUEST, unknown.getStatusCode());
        assertEquals("Script not found", unknown.getBody().path("message").asText());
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
