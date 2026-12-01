package com.example.youtubetrend.media.controller;

import com.example.youtubetrend.media.dto.GeneratedMediaResponse;
import com.example.youtubetrend.media.service.MediaGenerationService;
import com.example.youtubetrend.media.service.MediaGenerationService.StoredImage;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class MediaGenerationController {
    private final MediaGenerationService service;
    public MediaGenerationController(MediaGenerationService service) { this.service = service; }

    @PostMapping("/asset-plans/{assetPlanId}/items/{sequence}/generations")
    @ResponseStatus(HttpStatus.CREATED)
    public GeneratedMediaResponse generate(@PathVariable UUID assetPlanId, @PathVariable int sequence) {
        return service.generate(assetPlanId, sequence);
    }

    @GetMapping("/asset-plans/{assetPlanId}/generations")
    public List<GeneratedMediaResponse> list(@PathVariable UUID assetPlanId) {
        return service.list(assetPlanId);
    }

    @GetMapping("/generated-media/{mediaId}")
    public GeneratedMediaResponse get(@PathVariable UUID mediaId) { return service.get(mediaId); }

    @PostMapping("/generated-media/{mediaId}/review")\n    public GeneratedMediaResponse review(@PathVariable UUID mediaId, @RequestBody ReviewRequest request) {\n        return service.review(mediaId, request.status(), request.note());\n    }\n\n    public record ReviewRequest(String status, String note) {}\n\n    @GetMapping("/generated-media/{mediaId}/content")
    public ResponseEntity<byte[]> content(@PathVariable UUID mediaId) {
        StoredImage image = service.content(mediaId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.mimeType()))
            .cacheControl(CacheControl.noCache()).body(image.bytes());
    }
}