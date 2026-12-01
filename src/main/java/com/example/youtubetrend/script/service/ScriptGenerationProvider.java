package com.example.youtubetrend.script.service;

import com.example.youtubetrend.analysis.model.VideoAnalysis;
import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.collection.model.CollectedVideo;
import com.example.youtubetrend.opportunity.model.ContentOpportunity;

public interface ScriptGenerationProvider {
    GeneratedScript generate(Channel channel, ContentOpportunity opportunity, VideoAnalysis analysis,
                             CollectedVideo source, VideoFormat format, int targetDurationSeconds,
                             String tone);
    String modelName();
}