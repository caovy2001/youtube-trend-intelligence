package com.example.youtubetrend.creator.controller;

import com.example.youtubetrend.creator.dto.CreatorMediaResponse;
import com.example.youtubetrend.creator.service.CreatorMediaService;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class CreatorMediaController {
    private final CreatorMediaService service;
    public CreatorMediaController(CreatorMediaService service) { this.service = service; }

    @PostMapping(value="/asset-plans/{planId}/items/{sequence}/uploads", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CreatorMediaResponse upload(@PathVariable UUID planId, @PathVariable int sequence,
        @RequestParam String category, @RequestParam MultipartFile file) {
        return service.upload(planId, sequence, category, file);
    }

    @GetMapping("/asset-plans/{planId}/items/{sequence}/uploads")
    public List<CreatorMediaResponse> list(@PathVariable UUID planId, @PathVariable int sequence) {
        return service.list(planId, sequence);
    }

    @GetMapping("/creator-media/{mediaId}")
    public CreatorMediaResponse get(@PathVariable UUID mediaId) { return service.get(mediaId); }

    @PostMapping("/creator-media/{mediaId}/review")
    public CreatorMediaResponse review(@PathVariable UUID mediaId, @RequestBody ReviewRequest request) {
        return service.review(mediaId, request.status(), request.note());
    }

    public record ReviewRequest(String status, String note) {}

    @GetMapping("/creator-media/{mediaId}/content")
    public ResponseEntity<Resource> content(@PathVariable UUID mediaId) {
        Resource file = service.content(mediaId);
        return ResponseEntity.ok().cacheControl(CacheControl.noCache()).body(file);
    }
}
