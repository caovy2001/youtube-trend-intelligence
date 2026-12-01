package com.example.youtubetrend.creator;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:creator-media-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false",
    "app.creator-media.storage-directory=./build/test-creator-media"
})
@AutoConfigureMockMvc
class CreatorMediaIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private AssetPlanRepository plans;
    @Autowired private ObjectMapper mapper;
    private AssetPlan plan;

    @BeforeEach void setUp() {
        plans.deleteAll();
        String assets = """
            [{"sequence":1,"sectionHeading":"Footage","category":"VIDEO_CLIP","title":"Demo clip",
            "purpose":"Show the product","description":"Creator footage","productionPrompt":"Record the app",
            "timelineStartSeconds":0,"suggestedDurationSeconds":10,"aspectRatio":"16:9",
            "suggestedProductionMethod":"CREATOR_UPLOAD","rightsNotes":"Creator-owned",
            "verificationNotes":[],"status":"DRAFT"}]
            """;
        plan = plans.save(new AssetPlan(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
            UUID.randomUUID(),1,VideoFormat.LONG_FORM,"16:9",assets,"[]"));
    }

    @Test void uploadsListsAndReviewsCreatorVideoIdempotently() throws Exception {
        byte[] mp4 = new byte[]{0,0,0,24,'f','t','y','p','i','s','o','m',0,0,0,0};
        MockMultipartFile file = new MockMultipartFile("file","clip.mp4","video/mp4",mp4);
        String response = mvc.perform(multipart("/api/asset-plans/{planId}/items/1/uploads",plan.getId())
                .file(file).param("category","VIDEO_CLIP"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.reviewStatus").value("PENDING"))
            .andExpect(jsonPath("$.mimeType").value("video/mp4")).andReturn().getResponse().getContentAsString();
        JsonNode saved = mapper.readTree(response);
        String mediaId = saved.get("id").asText();

        mvc.perform(multipart("/api/asset-plans/{planId}/items/1/uploads",plan.getId())
                .file(new MockMultipartFile("file","clip.mp4","video/mp4",mp4)).param("category","VIDEO_CLIP"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(mediaId));

        mvc.perform(get("/api/asset-plans/{planId}/items/1/uploads",plan.getId()))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(mediaId));

        mvc.perform(post("/api/creator-media/{mediaId}/review",mediaId)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"APPROVED\",\"note\":\"Verified source\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.reviewStatus").value("APPROVED"));

        mvc.perform(post("/api/creator-media/{mediaId}/review",mediaId)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"REJECTED\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/creator-media/{mediaId}/content",mediaId))
            .andExpect(status().isOk()).andExpect(content().bytes(mp4));
    }

    @Test void rejectsMismatchedCategoryAndMalformedFile() throws Exception {
        mvc.perform(multipart("/api/asset-plans/{planId}/items/1/uploads",plan.getId())
                .file(new MockMultipartFile("file","clip.mp4","video/mp4",new byte[]{1,2,3,4}))
                .param("category","AUDIO"))
            .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/asset-plans/{planId}/items/1/uploads",plan.getId())
                .file(new MockMultipartFile("file","clip.mp4","video/mp4",new byte[]{1,2,3,4}))
                .param("category","VIDEO_CLIP"))
            .andExpect(status().isBadRequest());
    }
}
