package com.example.youtubetrend.creator;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:creator-media-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa","spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","spring.flyway.enabled=false",
    "app.creator-media.storage-directory=./build/test-creator-media"
})
@AutoConfigureTestRestTemplate
class CreatorMediaIntegrationTest {
    @Autowired private TestRestTemplate rest;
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
        ResponseEntity<String> first = upload(mp4,"VIDEO_CLIP");
        assertEquals(HttpStatus.CREATED,first.getStatusCode());
        JsonNode saved = mapper.readTree(first.getBody());
        String mediaId = saved.get("id").asText();
        assertEquals("PENDING",saved.get("reviewStatus").asText());
        assertEquals("video/mp4",saved.get("mimeType").asText());
        ResponseEntity<String> metadata=rest.getForEntity("/api/creator-media/"+mediaId,String.class);
        assertEquals(HttpStatus.OK,metadata.getStatusCode());
        assertEquals(mediaId,mapper.readTree(metadata.getBody()).get("id").asText());

        ResponseEntity<String> duplicate = upload(mp4,"VIDEO_CLIP");
        assertEquals(HttpStatus.CREATED,duplicate.getStatusCode());
        assertEquals(mediaId,mapper.readTree(duplicate.getBody()).get("id").asText());

        ResponseEntity<String> listed = rest.getForEntity(
            "/api/asset-plans/"+plan.getId()+"/items/1/uploads",String.class);
        assertEquals(HttpStatus.OK,listed.getStatusCode());
        assertEquals(mediaId,mapper.readTree(listed.getBody()).get(0).get("id").asText());

        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> approved = rest.exchange("/api/creator-media/"+mediaId+"/review",
            HttpMethod.POST,new HttpEntity<>("{\"status\":\"APPROVED\",\"note\":\"Verified source\"}",jsonHeaders),String.class);
        assertEquals(HttpStatus.OK,approved.getStatusCode());
        assertEquals("APPROVED",mapper.readTree(approved.getBody()).get("reviewStatus").asText());

        ResponseEntity<String> secondReview = rest.exchange("/api/creator-media/"+mediaId+"/review",
            HttpMethod.POST,new HttpEntity<>("{\"status\":\"REJECTED\"}",jsonHeaders),String.class);
        assertEquals(HttpStatus.BAD_REQUEST,secondReview.getStatusCode());
        ResponseEntity<byte[]> content = rest.getForEntity("/api/creator-media/"+mediaId+"/content",byte[].class);
        assertEquals(HttpStatus.OK,content.getStatusCode());
        assertArrayEquals(mp4,content.getBody());
    }

    @Test void rejectsMismatchedCategoryAndMalformedFile() {
        assertEquals(HttpStatus.BAD_REQUEST,upload(new byte[]{1,2,3,4},"AUDIO").getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,upload(new byte[]{1,2,3,4},"VIDEO_CLIP").getStatusCode());
    }


    @Test void rejectsInvalidSequenceAndUnsupportedCategory() {
        assertEquals(HttpStatus.BAD_REQUEST, upload(new byte[]{0,0,0,24,'f','t','y','p','i','s','o','m',0,0,0,0},"UNKNOWN").getStatusCode());

        ByteArrayResource resource = new ByteArrayResource(
            new byte[]{0,0,0,24,'f','t','y','p','i','s','o','m',0,0,0,0}) {
            @Override public String getFilename() { return "clip.mp4"; }
        };
        MultiValueMap<String,Object> body = new LinkedMultiValueMap<>();
        body.add("category","VIDEO_CLIP");
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType("video/mp4"));
        fileHeaders.setContentDispositionFormData("file","clip.mp4");
        body.add("file",new HttpEntity<>(resource,fileHeaders));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<String> negativeSequence = rest.postForEntity(
            "/api/asset-plans/"+plan.getId()+"/items/0/uploads",
            new HttpEntity<>(body,headers),String.class);
        assertEquals(HttpStatus.BAD_REQUEST,negativeSequence.getStatusCode());
    }

    @Test void rejectsUploadWhenDeclaredMimeDoesNotMatchDetectedContent() {
        byte[] mp4 = new byte[]{0,0,0,24,'f','t','y','p','i','s','o','m',0,0,0,0};
        ByteArrayResource resource = new ByteArrayResource(mp4) {
            @Override public String getFilename() { return "clip.mp4"; }
        };
        MultiValueMap<String,Object> body = new LinkedMultiValueMap<>();
        body.add("category","VIDEO_CLIP");
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType("video/webm"));
        fileHeaders.setContentDispositionFormData("file","clip.mp4");
        body.add("file",new HttpEntity<>(resource,fileHeaders));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<String> result = rest.postForEntity(
            "/api/asset-plans/"+plan.getId()+"/items/1/uploads",
            new HttpEntity<>(body,headers),String.class);
        assertEquals(HttpStatus.BAD_REQUEST,result.getStatusCode());
    }

    private ResponseEntity<String> upload(byte[] bytes,String category) {
        ByteArrayResource resource = new ByteArrayResource(bytes) {
            @Override public String getFilename() { return "clip.mp4"; }
        };
        MultiValueMap<String,Object> body = new LinkedMultiValueMap<>();
        body.add("category",category);
        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType("video/mp4"));
        fileHeaders.setContentDispositionFormData("file","clip.mp4");
        body.add("file",new HttpEntity<>(resource,fileHeaders));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return rest.postForEntity("/api/asset-plans/"+plan.getId()+"/items/1/uploads",
            new HttpEntity<>(body,headers),String.class);
    }
}
