package com.example.youtubetrend.script.service;

import com.example.youtubetrend.analysis.repository.VideoAnalysisRepository;
import com.example.youtubetrend.channel.model.*;
import com.example.youtubetrend.channel.repository.ChannelRepository;
import com.example.youtubetrend.collection.repository.CollectedVideoRepository;
import com.example.youtubetrend.opportunity.model.*;
import com.example.youtubetrend.opportunity.repository.ContentOpportunityRepository;
import com.example.youtubetrend.script.dto.*;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.repository.VideoScriptRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class ScriptGenerationService {
    private final ContentOpportunityRepository opportunities;
    private final ChannelRepository channels;
    private final VideoAnalysisRepository analyses;
    private final CollectedVideoRepository videos;
    private final VideoScriptRepository scripts;
    private final ScriptGenerationProvider provider;
    private final ObjectMapper mapper;

    public ScriptGenerationService(ContentOpportunityRepository opportunities, ChannelRepository channels,
        VideoAnalysisRepository analyses, CollectedVideoRepository videos, VideoScriptRepository scripts,
        ScriptGenerationProvider provider, ObjectMapper mapper) {
        this.opportunities = opportunities; this.channels = channels; this.analyses = analyses;
        this.videos = videos; this.scripts = scripts; this.provider = provider; this.mapper = mapper;
    }

    @Transactional
    public VideoScriptResponse generate(UUID opportunityId, ScriptGenerationRequest request) {
        ContentOpportunity opportunity = opportunities.findById(opportunityId)
            .orElseThrow(() -> new IllegalArgumentException("Opportunity not found"));
        if (opportunity.getReviewStatus() != ReviewStatus.APPROVED) {
            throw new IllegalArgumentException("Only APPROVED opportunities can generate scripts");
        }
        VideoFormat format = request.format();
        Channel channel = channels.findById(opportunity.getChannelId())
            .orElseThrow(() -> new IllegalArgumentException("Channel not found"));
        if (!channel.getVideoFormats().contains(format)) {
            throw new IllegalArgumentException("Video format is not enabled for this channel: " + format);
        }
        int duration = resolveDuration(channel, format, request.targetDurationSeconds());
        var analysis = analyses.findById(opportunity.getAnalysisId())
            .orElseThrow(() -> new IllegalArgumentException("Opportunity analysis not found"));
        var source = videos.findById(opportunity.getCollectedVideoId())
            .orElseThrow(() -> new IllegalArgumentException("Source video not found"));

        GeneratedScript draft = provider.generate(channel, opportunity, analysis, source,
            format, duration, request.tone());
        try {
            int version = scripts.countByOpportunityIdAndFormat(opportunityId, format) + 1;
            VideoScript saved = scripts.save(new VideoScript(opportunityId, channel.getId(),
                analysis.getId(), source.getId(), format, version, duration, draft.title(),
                draft.hook(), mapper.writeValueAsString(draft.sections()), draft.closing(),
                mapper.writeValueAsString(draft.researchNotes()), "OPENAI", provider.modelName()));
            return VideoScriptResponse.from(saved, mapper, source.getVideoUrl());
        } catch (Exception ex) {
            throw new IllegalStateException("Could not persist generated script", ex);
        }
    }

    @Transactional(readOnly = true)
    public List<VideoScriptResponse> list(UUID opportunityId) {
        if (!opportunities.existsById(opportunityId)) throw new IllegalArgumentException("Opportunity not found");
        return scripts.findByOpportunityIdOrderByCreatedAtDesc(opportunityId).stream()
            .map(script -> VideoScriptResponse.from(script, mapper,
                videos.findById(script.getCollectedVideoId()).map(v -> v.getVideoUrl()).orElse("")))
            .toList();
    }

    @Transactional(readOnly = true)
    public VideoScriptResponse get(UUID scriptId) {
        VideoScript script = scripts.findById(scriptId)
            .orElseThrow(() -> new IllegalArgumentException("Script not found"));
        String sourceUrl = videos.findById(script.getCollectedVideoId()).map(v -> v.getVideoUrl()).orElse("");
        return VideoScriptResponse.from(script, mapper, sourceUrl);
    }

    private int resolveDuration(Channel channel, VideoFormat format, Integer requested) {
        if (format == VideoFormat.LONG_FORM) {
            int min = channel.getTargetDurationMin() == null ? 8 : channel.getTargetDurationMin();
            int max = channel.getTargetDurationMax() == null ? 15 : channel.getTargetDurationMax();
            int seconds = requested == null ? min * 60 : requested;
            if (seconds < min * 60 || seconds > max * 60) {
                throw new IllegalArgumentException("LONG_FORM duration must be within channel range: " + min + "-" + max + " minutes");
            }
            return seconds;
        }
        int seconds = requested == null ? 60 : requested;
        if (seconds < 15 || seconds > 180) {
            throw new IllegalArgumentException("SHORTS duration must be between 15 and 180 seconds");
        }
        return seconds;
    }
}