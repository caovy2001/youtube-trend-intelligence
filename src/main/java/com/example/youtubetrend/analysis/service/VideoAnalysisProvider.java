package com.example.youtubetrend.analysis.service;

import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.collection.model.CollectedVideo;

public interface VideoAnalysisProvider {
    AnalysisDraft analyze(Channel channel, CollectedVideo video);
}
