package com.example.youtubetrend.stock;

import com.example.youtubetrend.stock.service.PixabayVideoProvider;
import com.example.youtubetrend.stock.service.StockVideoCandidate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.containsString;

class PixabayVideoProviderTest {
    @Test
    void mapsPixabayVariantsAndCachesSearchForTwentyFourHours() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://pixabay.test/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String payload = """
            {
              "total": 1,
              "totalHits": 1,
              "hits": [{
                "id": 918273,
                "pageURL": "https://pixabay.com/videos/robot-918273/",
                "duration": 18,
                "user_id": 123,
                "user": "Creator",
                "videos": {
                  "large": {"url":"https://cdn.pixabay.com/video/robot-large.mp4","width":1920,"height":1080,"thumbnail":"https://cdn.pixabay.com/video/robot-large.jpg"},
                  "medium": {"url":"https://cdn.pixabay.com/video/robot-medium.mp4","width":1280,"height":720,"thumbnail":"https://cdn.pixabay.com/video/robot-medium.jpg"},
                  "small": {"url":"https://cdn.pixabay.com/video/robot-small.mp4","width":640,"height":360,"thumbnail":"https://cdn.pixabay.com/video/robot-small.jpg"},
                  "tiny": {"url":"","width":0,"height":0,"thumbnail":""}
                }
              }]
            }
            """;
        server.expect(requestTo(containsString("/videos/?key=test-key&q=robot&page=1&per_page=10&safesearch=true")))
            .andRespond(withSuccess(payload, MediaType.APPLICATION_JSON));

        PixabayVideoProvider provider = new PixabayVideoProvider("test-key", builder.build(), new ObjectMapper(), Files.createTempDirectory("pixabay-cache-test"));
        List<StockVideoCandidate> first = provider.search("robot", "landscape", "medium", 1, 10);
        List<StockVideoCandidate> cached = provider.search("robot", "landscape", "medium", 1, 10);

        assertEquals(1, first.size());
        assertEquals(first, cached);
        StockVideoCandidate candidate = first.get(0);
        assertEquals(918273L, candidate.id());
        assertEquals("Creator", candidate.creatorName());
        assertEquals("https://pixabay.com/users/Creator-123/", candidate.creatorUrl());
        assertEquals(18, candidate.durationSeconds());
        assertEquals(1920, candidate.width());
        assertEquals(1080, candidate.height());
        assertEquals(2, candidate.files().size());
        assertTrue(candidate.files().stream().allMatch(file -> file.downloadUrl().startsWith("https://cdn.pixabay.com/")));
        server.verify();
    }

    @Test
    void failsClearlyWhenApiKeyIsMissing() {
        PixabayVideoProvider provider = new PixabayVideoProvider("", RestClient.builder().build());
        IllegalStateException error = assertThrows(IllegalStateException.class,
            () -> provider.search("robot", "landscape", "medium", 1, 10));
        assertTrue(error.getMessage().contains("PIXABAY_API_KEY"));
    }
}
