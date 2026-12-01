package com.example.youtubetrend.collection;

import com.example.youtubetrend.collection.service.YouTubeApiClient;
import com.example.youtubetrend.collection.service.YouTubeApiProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:youtube-json;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.flyway.enabled=false"
})
class YouTubeApiClientJsonDeserializationTest {
    @Autowired private RestClient.Builder restClientBuilder;

    @Test
    void shouldDeserializeSearchAndVideoResponsesWithSpringConfiguredConverter() {
        RestClient.Builder builder = restClientBuilder.clone();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        YouTubeApiProperties properties = new YouTubeApiProperties();
        properties.setBaseUrl("https://youtube.test/youtube/v3");
        properties.setApiKey("test-api-key");
        YouTubeApiClient client = new YouTubeApiClient(builder, properties);

        server.expect(requestTo(containsString("/youtube/v3/search")))
                .andRespond(withSuccess("""
                        {"items":[{"id":{"videoId":"video-1"}},{"id":{"videoId":"video-2"}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("/youtube/v3/videos")))
                .andRespond(withSuccess("""
                        {"items":[{"id":"video-1","snippet":{"title":"Test video"}}]}
                        """, MediaType.APPLICATION_JSON));

        assertEquals(List.of("video-1", "video-2"),
                client.searchVideoIds("AI", "VN", "vi"));
        assertEquals("Test video",
                client.getVideos(List.of("video-1")).path("items").get(0).path("snippet").path("title").asText());

        server.verify();
    }
}
