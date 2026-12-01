package com.example.youtubetrend.assets.service;

import com.example.youtubetrend.assets.dto.AssetPlanResponse;
import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.repository.VideoScriptRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class AssetPlanningService {
    private final VideoScriptRepository scripts;
    private final AssetPlanRepository plans;
    private final AssetPlanningProvider provider;
    private final ObjectMapper mapper;

    public AssetPlanningService(VideoScriptRepository scripts, AssetPlanRepository plans,
                                AssetPlanningProvider provider, ObjectMapper mapper) {
        this.scripts = scripts; this.plans = plans; this.provider = provider; this.mapper = mapper;
    }

    @Transactional
    public AssetPlanResponse create(UUID scriptId) {
        VideoScript script = scripts.findById(scriptId)
            .orElseThrow(() -> new IllegalArgumentException("Script not found"));
        List<AssetItem> items = provider.createPlan(script);
        try {
            int version = plans.countByScriptId(scriptId) + 1;
            String ratio = script.getFormat().name().equals("SHORTS") ? "9:16" : "16:9";
            AssetPlan plan = plans.save(new AssetPlan(scriptId, script.getChannelId(),
                script.getOpportunityId(), script.getCollectedVideoId(), version, script.getFormat(),
                ratio, mapper.writeValueAsString(items), script.getResearchNotesJson()));
            return AssetPlanResponse.from(plan, mapper);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not persist asset plan", ex);
        }
    }

    @Transactional(readOnly = true)
    public List<AssetPlanResponse> list(UUID scriptId) {
        if (!scripts.existsById(scriptId)) throw new IllegalArgumentException("Script not found");
        return plans.findByScriptIdOrderByCreatedAtDesc(scriptId).stream()
            .map(plan -> AssetPlanResponse.from(plan, mapper)).toList();
    }

    @Transactional(readOnly = true)
    public AssetPlanResponse get(UUID planId) {
        AssetPlan plan = plans.findById(planId)
            .orElseThrow(() -> new IllegalArgumentException("Asset plan not found"));
        return AssetPlanResponse.from(plan, mapper);
    }
}