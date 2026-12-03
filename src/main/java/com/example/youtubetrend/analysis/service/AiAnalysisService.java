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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@Service
public class AiAnalysisService {
    private static final int MAX_VIDEOS_PER_RUN = 25;
    private static final int MAX_PARALLEL_ANALYSES = 3;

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
        List<CollectedVideo> topVideos = videos.findByCollectionRunIdOrderByOpportunityScoreDesc(runId)
            .stream()
            .limit(MAX_VIDEOS_PER_RUN)
            .filter(video -> !analyses.existsByCollectedVideoId(video.getId()))
            .limit(manualMode ? 1 : MAX_VIDEOS_PER_RUN)
            .toList();

        if (topVideos.isEmpty()) return List.of();

        // Manual ChatGPT handoff must remain sequential; provider-backed requests run three at a time.
        int parallelism = manualMode ? 1 : MAX_PARALLEL_ANALYSES;
        ExecutorService executor = Executors.newFixedThreadPool(parallelism);
        try {
            List<java.util.concurrent.Callable<VideoAnalysis>> tasks = topVideos.stream()
                .map(video -> (java.util.concurrent.Callable<VideoAnalysis>) () -> analyzeAndPersist(run, channel, video))
                .toList();
            List<Future<VideoAnalysis>> futures = executor.invokeAll(tasks);
            List<VideoAnalysis> result = new ArrayList<>();
            for (Future<VideoAnalysis> future : futures) {
                try {
                    result.add(future.get());
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    if (cause instanceof RuntimeException runtimeException) throw runtimeException;
                    throw new IllegalStateException("Video analysis failed", cause);
                }
            }
            return result;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Video analysis was interrupted", ex);
        } finally {
            executor.shutdown();
        }
    }

    private VideoAnalysis analyzeAndPersist(CollectionRun run, Channel channel, CollectedVideo video) {
        AnalysisDraft draft = provider.analyze(channel, video);
        try {
            String evidence = mapper.writeValueAsString(Map.of(
                "source", "YouTube public metadata",
                "videoId", video.getYoutubeVideoId(),
                "warning", "No transcript analysis was performed"
            ));
            return analyses.save(new VideoAnalysis(channel.getId(), run.getId(), video.getId(),
                draft.topic(), draft.summary(), draft.audienceFit(), draft.hook(),
                draft.contentAngle(), draft.formatSuggestion(), evidence, manualMode ? "CHATGPT_MANUAL" : "OPENAI"));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not persist OpenAI video analysis", ex);
        }
    }
}
