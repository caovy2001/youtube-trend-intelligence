package com.example.youtubetrend.media.controller;

import com.example.youtubetrend.media.dto.VideoPackagingResponse;
import com.example.youtubetrend.media.service.VideoPackagingService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class VideoPackagingController {
    private final VideoPackagingService service;
    public VideoPackagingController(VideoPackagingService service){this.service=service;}

    @PostMapping("/asset-plans/{planId}/seo")
    @ResponseStatus(HttpStatus.CREATED)
    public VideoPackagingResponse generate(@PathVariable UUID planId){return service.generate(planId);}

    @GetMapping("/asset-plans/{planId}/seo")
    public List<VideoPackagingResponse> list(@PathVariable UUID planId){return service.list(planId);}

    @GetMapping("/video-packaging/{metadataId}")
    public VideoPackagingResponse get(@PathVariable UUID metadataId){return service.get(metadataId);}

    @PostMapping("/video-packaging/{metadataId}/review")
    public VideoPackagingResponse review(@PathVariable UUID metadataId,@RequestBody ReviewRequest request){
        return service.review(metadataId,request.status(),request.note());
    }

    public record ReviewRequest(String status,String note){}
}
