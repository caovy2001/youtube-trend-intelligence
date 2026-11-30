package com.example.youtubetrend.keyword.controller;

import com.example.youtubetrend.keyword.dto.*;
import com.example.youtubetrend.keyword.service.KeywordService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/channels/{channelId}/keywords")
public class KeywordController {
    private final KeywordService service;
    public KeywordController(KeywordService service) { this.service = service; }

    @PostMapping("/generate")
    @ResponseStatus(HttpStatus.CREATED)
    public List<KeywordResponse> generate(@PathVariable UUID channelId,
        @Valid @RequestBody KeywordGenerationRequest request) {
        return service.generate(channelId, request);
    }

    @GetMapping
    public List<KeywordResponse> list(@PathVariable UUID channelId) {
        return service.list(channelId);
    }
}
