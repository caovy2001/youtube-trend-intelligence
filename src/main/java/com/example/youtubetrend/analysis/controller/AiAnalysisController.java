package com.example.youtubetrend.analysis.controller;

import com.example.youtubetrend.analysis.model.VideoAnalysis;
import com.example.youtubetrend.analysis.repository.VideoAnalysisRepository;
import com.example.youtubetrend.analysis.service.AiAnalysisService;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/collection-runs/{runId}/analysis")
public class AiAnalysisController {
    private final AiAnalysisService service;
    private final VideoAnalysisRepository repository;

    public AiAnalysisController(AiAnalysisService service, VideoAnalysisRepository repository) {
        this.service = service;
        this.repository = repository;
    }

    @PostMapping
    public List<VideoAnalysis> analyze(@PathVariable UUID runId) {
        return service.analyze(runId);
    }

    @GetMapping
    public List<VideoAnalysis> list(@PathVariable UUID runId) {
        return repository.findByCollectionRunIdOrderByCreatedAtDesc(runId);
    }
}
