package com.example.youtubetrend.publishing.controller;

import com.example.youtubetrend.publishing.dto.YouTubeFeedbackResponse;
import com.example.youtubetrend.publishing.service.YouTubeFeedbackService;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/youtube/video-projects/{projectId}/feedback")
public class YouTubeFeedbackController {
    private final YouTubeFeedbackService service;
    public YouTubeFeedbackController(YouTubeFeedbackService service){this.service=service;}

    @PostMapping
    public YouTubeFeedbackResponse generate(@PathVariable UUID projectId){
        return service.generate(projectId);
    }

    @GetMapping
    public YouTubeFeedbackResponse latest(@PathVariable UUID projectId){
        return service.latest(projectId);
    }

    @GetMapping("/history")
    public List<YouTubeFeedbackResponse> history(@PathVariable UUID projectId){
        return service.history(projectId);
    }
}
