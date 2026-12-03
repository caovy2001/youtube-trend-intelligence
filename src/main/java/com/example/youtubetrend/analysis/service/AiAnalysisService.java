package com.example.youtubetrend.analysis.service;

import com.example.youtubetrend.analysis.model.VideoAnalysis;
import com.example.youtubetrend.analysis.repository.VideoAnalysisRepository;
import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.channel.repository.ChannelRepository;
import com.example.youtubetrend.collection.model.CollectionRun;
import com.example.youtubetrend.collection.model.CollectedVideo;
import com.example.youtubetrend.collection.repository.CollectionRunRepository;
import com.example.youtubetrend.collection.repository.CollectedVideoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AiAnalysisService {
    private static final int MAX_VIDEOS_PER_RUN = 25;

    private final CollectedVideoRepository videos;
    private final CollectionRunRepository runs;
    private final ChannelRepository channels;
    private final VideoAnalysisRepository analyses;
    private final VideoAnalysisProvider provider;
    private final ObjectMapper mapper;
    private final boolean manualMode;

    public AiAnalysisService(CollectedVideoRepository videos, CollectionRunRepository runs,
        ChannelRepository channels, VideoAnalysisRepository analyses,
        VideoAnalysisProvider provider, ObjectMapper mapper,
        @Value("${app.analysis.api-key:}") String apiKey) {
        this.videos = videos;
        this.runs = runs;
        this.channels = channels;
        this.analyses = analyses;
        this.provider = provider;
        this.mapper = mapper;
        this.manualMode = provider instanceof OpenAiVideoAnalysisProvider && (apiKey == null || apiKey.isBlank());
    }

    // Persist each successful video independently so a later provider failure cannot roll back earlier results.
    public List<VideoAnalysis> analyze(UUID runId) {
        CollectionRun run = runs.findById(runId)
            .orElseThrow(() -> new IllegalArgumentException("Collection run not found"));
        Channel channel = channels.findById(run.getChannelId())
            .orElseThrow(() -> new IllegalArgumentException("Channel not found"));
        List<VideoAnalysis> result = new ArrayList<>();
        List<CollectedVideo> topVideos = videos.findByCollectionRunIdOrderByOpportunityScoreDesc(runId)
            .stream()
            .limit(MAX_VIDEOS_PER_RUN)
            .toList();

        for (CollectedVideo video : topVideos) {
            if (analyses.existsByCollectedVideoId(video.getId())) continue;
            AnalysisDraft draft = provider.analyze(channel, video);
            try {
                String evidence = mapper.writeValueAsString(Map.of(
                    "source", "YouTube public metadata",
                    "videoId", video.getYoutubeVideoId(),
                    "warning", "No transcript analysis was performed"
                ));
                result.add(analyses.save(new VideoAnalysis(channel.getId(), run.getId(), video.getId(),
                    draft.topic(), draft.summary(), draft.audienceFit(), draft.hook(),
                    draft.contentAngle(), draft.formatSuggestion(), evidence, manualMode ? "CHATGPT_MANUAL" : "OPENAI")));
                if (manualMode) break;
            } catch (Exception ex) {
                throw new IllegalStateException("Could not persist OpenAI video analysis", ex);
            }
        }
        return result;
    }
}
