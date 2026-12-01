package com.example.youtubetrend.assets.service;

import com.example.youtubetrend.script.model.VideoScript;
import java.util.List;

public interface AssetPlanningProvider {
    List<AssetItem> createPlan(VideoScript script);
}