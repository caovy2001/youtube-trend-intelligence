package com.example.youtubetrend.media.service;

import com.example.youtubetrend.script.model.VideoScript;

public interface SeoGenerationProvider {
    GeneratedSeoMetadata generate(VideoScript script);
    String modelName();
}
