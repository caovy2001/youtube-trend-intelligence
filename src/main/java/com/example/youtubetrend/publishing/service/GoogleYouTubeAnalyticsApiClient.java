package com.example.youtubetrend.publishing.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import java.time.LocalDate;

@Component
public class GoogleYouTubeAnalyticsApiClient implements YouTubeAnalyticsApiClient {
    private static final String METRICS="views,estimatedMinutesWatched,averageViewDuration,likes,comments,shares,subscribersGained,subscribersLost";
    private final RestClient analytics=RestClient.builder().baseUrl("https://youtubeanalytics.googleapis.com/v2").build();

    @Override
    public JsonNode queryVideoReport(String token,String videoId,LocalDate startDate,LocalDate endDate) {
        String uri=UriComponentsBuilder.fromPath("/reports").queryParam("ids","channel==MINE")
            .queryParam("startDate",startDate).queryParam("endDate",endDate).queryParam("metrics",METRICS)
            .queryParam("dimensions","day").queryParam("filters","video=="+videoId)
            .queryParam("sort","day").build().encode().toUriString();
        return analytics.get().uri(uri).headers(h->h.setBearerAuth(token)).retrieve().body(JsonNode.class);
    }
}
