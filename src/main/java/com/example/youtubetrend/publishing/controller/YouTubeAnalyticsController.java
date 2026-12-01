package com.example.youtubetrend.publishing.controller;

import com.example.youtubetrend.publishing.dto.YouTubeAnalyticsResponse;
import com.example.youtubetrend.publishing.service.YouTubeAnalyticsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/youtube/video-projects/{projectId}/analytics")
public class YouTubeAnalyticsController {
    private final YouTubeAnalyticsService service;
    public YouTubeAnalyticsController(YouTubeAnalyticsService service){this.service=service;}

    @PostMapping("/refresh")
    public List<YouTubeAnalyticsResponse> refresh(@PathVariable UUID projectId,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return service.refresh(projectId,startDate,endDate);
    }

    @GetMapping
    public List<YouTubeAnalyticsResponse> list(@PathVariable UUID projectId){return service.list(projectId);}
}
