package com.example.youtubetrend.assets.controller;

import com.example.youtubetrend.assets.dto.AssetPlanResponse;
import com.example.youtubetrend.assets.service.AssetPlanningService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AssetPlanController {
    private final AssetPlanningService service;
    public AssetPlanController(AssetPlanningService service) { this.service = service; }

    @PostMapping("/scripts/{scriptId}/asset-plans")
    @ResponseStatus(HttpStatus.CREATED)
    public AssetPlanResponse create(@PathVariable UUID scriptId) { return service.create(scriptId); }

    @GetMapping("/scripts/{scriptId}/asset-plans")
    public List<AssetPlanResponse> list(@PathVariable UUID scriptId) { return service.list(scriptId); }

    @GetMapping("/asset-plans/{assetPlanId}")
    public AssetPlanResponse get(@PathVariable UUID assetPlanId) { return service.get(assetPlanId); }
}