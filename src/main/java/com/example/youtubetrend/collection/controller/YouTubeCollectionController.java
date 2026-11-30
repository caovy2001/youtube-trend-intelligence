package com.example.youtubetrend.collection.controller;

import com.example.youtubetrend.collection.dto.*;
import com.example.youtubetrend.collection.service.YouTubeCollectionService;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class YouTubeCollectionController {
    private final YouTubeCollectionService service;
    public YouTubeCollectionController(YouTubeCollectionService service) { this.service = service; }

    @PostMapping("/channels/{channelId}/collection-runs")
    public CollectionRunResponse collect(@PathVariable UUID channelId) { return service.collect(channelId); }

    @GetMapping("/channels/{channelId}/collected-videos")
    public List<CollectedVideoResponse> listVideos(@PathVariable UUID channelId) {
        return service.listVideos(channelId);
    }

    @GetMapping("/collection-runs/{runId}/videos")
    public List<CollectedVideoResponse> listRunVideos(@PathVariable UUID runId) {
        return service.listRunVideos(runId);
    }
}
