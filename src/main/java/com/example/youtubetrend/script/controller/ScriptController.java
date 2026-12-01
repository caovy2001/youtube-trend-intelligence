package com.example.youtubetrend.script.controller;

import com.example.youtubetrend.script.dto.*;
import com.example.youtubetrend.script.service.ScriptGenerationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ScriptController {
    private final ScriptGenerationService service;
    public ScriptController(ScriptGenerationService service) { this.service = service; }

    @PostMapping("/opportunities/{opportunityId}/scripts")
    @ResponseStatus(HttpStatus.CREATED)
    public VideoScriptResponse generate(@PathVariable UUID opportunityId,
                                        @Valid @RequestBody ScriptGenerationRequest request) {
        return service.generate(opportunityId, request);
    }

    @GetMapping("/opportunities/{opportunityId}/scripts")
    public List<VideoScriptResponse> list(@PathVariable UUID opportunityId) {
        return service.list(opportunityId);
    }

    @GetMapping("/scripts/{scriptId}")
    public VideoScriptResponse get(@PathVariable UUID scriptId) { return service.get(scriptId); }
}