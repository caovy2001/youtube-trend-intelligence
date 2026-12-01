package com.example.youtubetrend.channel;

import com.example.youtubetrend.channel.model.VideoFormat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.*;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:channel-qa;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
    }
)
@AutoConfigureTestRestTemplate
class ChannelControllerIntegrationTest {
    @Autowired
    private TestRestTemplate rest;

    @Test
    void shouldCreateReadUpdateAndDeleteChannel() {
        Map<String, Object> request = validRequest();
        ResponseEntity<Map> created = rest.postForEntity("/api/channels", request, Map.class);

        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        assertNotNull(created.getBody());
        UUID id = UUID.fromString(created.getBody().get("id").toString());
        assertEquals("Tech Reviews", created.getBody().get("name"));

        ResponseEntity<Map> fetched = rest.getForEntity("/api/channels/" + id, Map.class);
        assertEquals(HttpStatus.OK, fetched.getStatusCode());
        assertEquals("Technology", fetched.getBody().get("niche"));
        assertTrue(((java.util.List<?>) fetched.getBody().get("contentPillars")).contains("Reviews"));
        assertTrue(((java.util.List<?>) fetched.getBody().get("videoFormats")).contains(VideoFormat.SHORTS.name()));

        Map<String, Object> update = validRequest();
        update.put("name", "Updated Tech Reviews");
        rest.put("/api/channels/" + id, update);

        ResponseEntity<Map> updated = rest.getForEntity("/api/channels/" + id, Map.class);
        assertEquals("Updated Tech Reviews", updated.getBody().get("name"));

        rest.delete("/api/channels/" + id);
        assertEquals(HttpStatus.NOT_FOUND,
            rest.getForEntity("/api/channels/" + id, Map.class).getStatusCode());
    }

    @Test
    void shouldRejectInvalidChannelAndInvalidRanges() {
        Map<String, Object> blankName = validRequest();
        blankName.put("name", " ");
        assertEquals(HttpStatus.BAD_REQUEST,
            rest.postForEntity("/api/channels", blankName, Map.class).getStatusCode());

        Map<String, Object> invalidAgeRange = validRequest();
        invalidAgeRange.put("targetAgeMin", 35);
        invalidAgeRange.put("targetAgeMax", 18);
        assertEquals(HttpStatus.BAD_REQUEST,
            rest.postForEntity("/api/channels", invalidAgeRange, Map.class).getStatusCode());

        Map<String, Object> invalidDurationRange = validRequest();
        invalidDurationRange.put("targetDurationMin", 30);
        invalidDurationRange.put("targetDurationMax", 10);
        assertEquals(HttpStatus.BAD_REQUEST,
            rest.postForEntity("/api/channels", invalidDurationRange, Map.class).getStatusCode());
    }

    @Test
    void shouldReturnNotFoundForUnknownChannel() {
        assertEquals(HttpStatus.NOT_FOUND,
            rest.getForEntity("/api/channels/" + UUID.randomUUID(), Map.class).getStatusCode());
    }

    private Map<String, Object> validRequest() {
        return new java.util.LinkedHashMap<>(Map.ofEntries(
            Map.entry("name", "Tech Reviews"),
            Map.entry("niche", "Technology"),
            Map.entry("description", "Practical technology reviews"),
            Map.entry("targetAgeMin", 18),
            Map.entry("targetAgeMax", 35),
            Map.entry("targetLanguage", "English"),
            Map.entry("targetMarket", "United States"),
            Map.entry("targetDurationMin", 5),
            Map.entry("targetDurationMax", 15),
            Map.entry("contentPillars", java.util.List.of("Reviews", "Tutorials")),
            Map.entry("videoFormats", java.util.List.of("LONG_FORM", "SHORTS"))
        ));
    }
}
