package com.example.youtubetrend.publishing.service;

import com.example.youtubetrend.publishing.dto.YouTubeAnalyticsResponse;
import com.example.youtubetrend.publishing.model.*;
import com.example.youtubetrend.publishing.repository.*;
import com.example.youtubetrend.video.repository.VideoProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import java.time.LocalDate;
import java.util.*;

@Service
public class YouTubeAnalyticsService {
    private static final String METRICS="views,estimatedMinutesWatched,averageViewDuration,likes,comments,shares,subscribersGained,subscribersLost";
    private final YouTubePublicationRepository publications;
    private final YouTubeCredentialRepository credentials;
    private final YouTubeAnalyticsSnapshotRepository snapshots;
    private final VideoProjectRepository projects;
    private final YouTubeTokenCipher cipher;
    private final YouTubeApiClient client;
    private final RestClient analytics=RestClient.builder().baseUrl("https://youtubeanalytics.googleapis.com/v2").build();

    public YouTubeAnalyticsService(YouTubePublicationRepository publications,YouTubeCredentialRepository credentials,
        YouTubeAnalyticsSnapshotRepository snapshots,VideoProjectRepository projects,YouTubeTokenCipher cipher,
        YouTubeApiClient client) {
        this.publications=publications;this.credentials=credentials;this.snapshots=snapshots;
        this.projects=projects;this.cipher=cipher;this.client=client;
    }

    @Transactional
    public List<YouTubeAnalyticsResponse> refresh(UUID projectId,LocalDate startDate,LocalDate endDate) {
        if(!projects.existsById(projectId))throw new IllegalArgumentException("Video project not found");
        YouTubePublication publication=publications.findByVideoProjectId(projectId)
            .orElseThrow(()->new IllegalStateException("Video project has not been uploaded to YouTube"));
        if(!"UPLOADED".equals(publication.getStatus())||publication.getYoutubeVideoId()==null)
            throw new IllegalStateException("YouTube publication must be UPLOADED before analytics can be collected");
        LocalDate latest=LocalDate.now().minusDays(3);
        if(startDate==null||endDate==null)throw new IllegalArgumentException("startDate and endDate are required");
        if(startDate.isAfter(endDate)||endDate.isAfter(latest)||startDate.isBefore(endDate.minusDays(364)))
            throw new IllegalArgumentException("Date range must be within the last 365 days and end at least 3 days ago");
        YouTubeCredential credential=credentials.findAll().stream().findFirst()
            .orElseThrow(()->new IllegalStateException("Connect a YouTube channel with OAuth before requesting analytics"));
        String token=client.refreshAccessToken(cipher.decrypt(credential.getRefreshTokenEncrypted()));
        String url=UriComponentsBuilder.fromPath("/reports").queryParam("ids","channel==MINE")
            .queryParam("startDate",startDate).queryParam("endDate",endDate).queryParam("metrics",METRICS)
            .queryParam("dimensions","day").queryParam("filters","video=="+publication.getYoutubeVideoId())
            .queryParam("sort","day").build().encode().toUriString();
        JsonNode report=analytics.get().uri(url).headers(h->h.setBearerAuth(token)).retrieve().body(JsonNode.class);
        if(report==null||!report.path("rows").isArray())return list(projectId);
        for(JsonNode row:report.path("rows")) {
            if(row.size()<9)continue;
            LocalDate date=LocalDate.parse(row.get(0).asText());
            YouTubeAnalyticsSnapshot snapshot=new YouTubeAnalyticsSnapshot(projectId,publication.getYoutubeVideoId(),date,
                row.get(1).asLong(),row.get(2).asDouble(),row.get(3).asDouble(),row.get(4).asLong(),
                row.get(5).asLong(),row.get(6).asLong(),row.get(7).asLong(),row.get(8).asLong());
            snapshots.findByVideoProjectIdAndReportDate(projectId,date).ifPresent(snapshots::delete);
            snapshots.save(snapshot);
        }
        return list(projectId);
    }

    @Transactional(readOnly=true)
    public List<YouTubeAnalyticsResponse> list(UUID projectId) {
        if(!projects.existsById(projectId))throw new IllegalArgumentException("Video project not found");
        return snapshots.findByVideoProjectIdOrderByReportDateAsc(projectId).stream().map(YouTubeAnalyticsResponse::from).toList();
    }
}
