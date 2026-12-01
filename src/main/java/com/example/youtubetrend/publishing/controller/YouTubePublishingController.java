package com.example.youtubetrend.publishing.controller;

import com.example.youtubetrend.publishing.dto.*;
import com.example.youtubetrend.publishing.service.YouTubePublishingService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/youtube")
public class YouTubePublishingController {
    private final YouTubePublishingService service;
    public YouTubePublishingController(YouTubePublishingService service){this.service=service;}

    @GetMapping("/connection")
    public YouTubeConnectionResponse connection(){return service.connection();}

    @PostMapping("/oauth/authorize")
    public Map<String,String> authorize(){return Map.of("authorizationUrl",service.authorizationUrl());}

    @GetMapping("/oauth/callback")
    public YouTubeConnectionResponse callback(@RequestParam String code,@RequestParam String state){
        return service.completeAuthorization(code,state);
    }

    @PostMapping("/video-projects/{projectId}/upload")
    @ResponseStatus(HttpStatus.CREATED)
    public YouTubePublicationResponse upload(@PathVariable UUID projectId,@RequestBody UploadRequest request){
        return service.publish(projectId,request.metadataId(),request.privacyStatus());
    }

    @PostMapping("/video-projects/{projectId}/publish-public")
    @ResponseStatus(HttpStatus.CREATED)
    public YouTubePublicationResponse publishPublic(@PathVariable UUID projectId,@RequestBody PublicUploadRequest request){
        return service.publishPublic(projectId,request.metadataId(),request.confirmPublic());
    }

    @GetMapping("/video-projects/{projectId}/publication")
    public YouTubePublicationResponse publication(@PathVariable UUID projectId){return service.publication(projectId);}

    public record UploadRequest(String metadataId,String privacyStatus){}
    public record PublicUploadRequest(String metadataId,boolean confirmPublic){}
}
