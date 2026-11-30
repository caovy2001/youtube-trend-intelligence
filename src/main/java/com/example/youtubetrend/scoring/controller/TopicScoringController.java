package com.example.youtubetrend.scoring.controller;

import com.example.youtubetrend.scoring.model.TopicScore;
import com.example.youtubetrend.scoring.service.TopicScoringService;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/collection-runs/{runId}/topic-scores")
public class TopicScoringController {
    private final TopicScoringService service;

    public TopicScoringController(TopicScoringService service) {
        this.service = service;
    }

    @PostMapping
    public List<TopicScore> score(@PathVariable UUID runId) {
        return service.scoreRun(runId);
    }
}
