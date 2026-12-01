package com.example.youtubetrend.media.service;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.media.dto.VideoPackagingResponse;
import com.example.youtubetrend.media.model.GeneratedMedia;
import com.example.youtubetrend.media.model.VideoPackaging;
import com.example.youtubetrend.media.repository.GeneratedMediaRepository;
import com.example.youtubetrend.media.repository.VideoPackagingRepository;
import com.example.youtubetrend.script.model.VideoScript;
import com.example.youtubetrend.script.repository.VideoScriptRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class VideoPackagingService {
    private final AssetPlanRepository plans;
    private final VideoScriptRepository scripts;
    private final GeneratedMediaRepository media;
    private final VideoPackagingRepository packaging;
    private final SeoGenerationProvider provider;
    private final ObjectMapper mapper;

    public VideoPackagingService(AssetPlanRepository plans,VideoScriptRepository scripts,GeneratedMediaRepository media,
        VideoPackagingRepository packaging,SeoGenerationProvider provider,ObjectMapper mapper){
        this.plans=plans;this.scripts=scripts;this.media=media;this.packaging=packaging;this.provider=provider;this.mapper=mapper;
    }

    @Transactional
    public VideoPackagingResponse generate(UUID planId){
        AssetPlan plan=plans.findById(planId).orElseThrow(()->new IllegalArgumentException("Asset plan not found"));
        VideoScript script=scripts.findById(plan.getScriptId()).orElseThrow(()->new IllegalArgumentException("Script not found for asset plan"));
        GeneratedSeoMetadata generated=provider.generate(script);
        try{
            int version=packaging.countByAssetPlanId(planId)+1;
            VideoPackaging record=packaging.save(new VideoPackaging(planId,version,generated.title(),generated.description(),
                mapper.writeValueAsString(generated.tags()),mapper.writeValueAsString(generated.hashtags()),
                generated.pinnedComment(),"OPENAI",provider.modelName()));
            media.findByAssetPlanIdOrderByCreatedAtDesc(planId).stream()
                .filter(m->"THUMBNAIL".equals(m.getMediaType())&&"APPROVED".equals(m.getReviewStatus()))
                .findFirst().ifPresent(m->record.setThumbnailMediaId(m.getId()));
            return VideoPackagingResponse.from(packaging.save(record),mapper);
        }catch(Exception ex){throw new IllegalStateException("Could not persist generated YouTube metadata",ex);}
    }

    @Transactional(readOnly=true)
    public List<VideoPackagingResponse> list(UUID planId){
        if(!plans.existsById(planId))throw new IllegalArgumentException("Asset plan not found");
        return packaging.findByAssetPlanIdOrderByCreatedAtDesc(planId).stream()
            .map(p->VideoPackagingResponse.from(p,mapper)).toList();
    }

    @Transactional(readOnly=true)
    public VideoPackagingResponse get(UUID id){
        return VideoPackagingResponse.from(packaging.findById(id)
            .orElseThrow(()->new IllegalArgumentException("Video metadata not found")),mapper);
    }

    @Transactional
    public VideoPackagingResponse review(UUID id,String status,String note){
        VideoPackaging record=packaging.findById(id)
            .orElseThrow(()->new IllegalArgumentException("Video metadata not found"));
        record.review(status,note);
        if ("APPROVED".equals(status) && record.getThumbnailMediaId() == null) {
            media.findByAssetPlanIdOrderByCreatedAtDesc(record.getAssetPlanId()).stream()
                .filter(m -> "THUMBNAIL".equals(m.getMediaType()) && "APPROVED".equals(m.getReviewStatus()))
                .findFirst().ifPresent(m -> record.setThumbnailMediaId(m.getId()));
        }
        return VideoPackagingResponse.from(record,mapper);
    }
}
