package com.example.youtubetrend.video.controller;

import com.example.youtubetrend.video.dto.VideoProjectResponse;
import com.example.youtubetrend.video.service.VideoProductionService;
import com.example.youtubetrend.creator.dto.CreatorVoiceoverSelectionResponse;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api")
public class VideoProductionController {
    private final VideoProductionService service;
    public VideoProductionController(VideoProductionService service){this.service=service;}

    @PostMapping(value="/asset-plans/{planId}/voiceover",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public VideoProjectResponse voiceover(@PathVariable UUID planId,@RequestPart("file") MultipartFile file){
        return service.uploadVoiceover(planId,file);
    }
    @PostMapping("/asset-plans/{planId}/voiceover/{mediaId}/select")
    public VideoProjectResponse selectCreatorVoiceover(@PathVariable UUID planId,@PathVariable UUID mediaId){
        return service.selectCreatorVoiceover(planId,mediaId);
    }

    @GetMapping("/video-projects/{projectId}/voiceover-selections")
    public List<CreatorVoiceoverSelectionResponse> voiceoverSelections(@PathVariable UUID projectId){
        return service.voiceoverSelections(projectId);
    }

    @PostMapping("/asset-plans/{planId}/render")
    @ResponseStatus(HttpStatus.CREATED)
    public VideoProjectResponse render(@PathVariable UUID planId){return service.render(planId);}
    @GetMapping("/video-projects/{projectId}/content")
    public ResponseEntity<FileSystemResource> content(@PathVariable UUID projectId){
        java.nio.file.Path file=service.content(projectId);
        return ResponseEntity.ok().contentType(MediaType.valueOf("video/mp4"))
            .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\""+file.getFileName()+"\"")
            .body(new FileSystemResource(file));
    }
}
