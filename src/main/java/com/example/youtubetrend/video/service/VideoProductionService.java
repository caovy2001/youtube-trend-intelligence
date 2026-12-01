package com.example.youtubetrend.video.service;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.assets.service.AssetItem;
import com.example.youtubetrend.creator.model.CreatorMedia;
import com.example.youtubetrend.creator.dto.CreatorVoiceoverSelectionResponse;
import com.example.youtubetrend.creator.model.CreatorVoiceoverSelection;
import com.example.youtubetrend.creator.repository.CreatorMediaRepository;
import com.example.youtubetrend.creator.repository.CreatorVoiceoverSelectionRepository;
import com.example.youtubetrend.media.model.GeneratedMedia;
import com.example.youtubetrend.media.repository.GeneratedMediaRepository;
import com.example.youtubetrend.stock.model.StockSelection;
import com.example.youtubetrend.stock.repository.StockSelectionRepository;
import com.example.youtubetrend.video.dto.VideoProjectResponse;
import com.example.youtubetrend.video.model.VideoProject;
import com.example.youtubetrend.video.repository.VideoProjectRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.nio.file.*;
import java.util.*;

@Service
public class VideoProductionService {
    private final AssetPlanRepository plans;
    private final GeneratedMediaRepository images;
    private final StockSelectionRepository stock;
    private final CreatorMediaRepository creatorMedia;
    private final CreatorVoiceoverSelectionRepository voiceoverSelections;
    private final VideoProjectRepository projects;
    private final ObjectMapper mapper;
    private final VideoRenderer renderer;
    private final Path imageDir, stockDir, creatorMediaDir, outputDir;
    private final long maxAudioBytes;

    public VideoProductionService(AssetPlanRepository plans, GeneratedMediaRepository images,
        StockSelectionRepository stock, CreatorMediaRepository creatorMedia,
        CreatorVoiceoverSelectionRepository voiceoverSelections, VideoProjectRepository projects,
        ObjectMapper mapper, VideoRenderer renderer,
        @Value("${app.media.storage-directory:./data/generated-media}") String imageDir,
        @Value("${app.stock.storage-directory:./data/stock-media}") String stockDir,
        @Value("${app.creator-media.storage-directory:./data/creator-media}") String creatorMediaDir,
        @Value("${app.video.storage-directory:./data/videos}") String outputDir,
        @Value("${app.video.max-audio-bytes:52428800}") long maxAudioBytes) {
        this.plans=plans; this.images=images; this.stock=stock; this.creatorMedia=creatorMedia;
        this.voiceoverSelections=voiceoverSelections; this.projects=projects; this.mapper=mapper; this.renderer=renderer;
        this.imageDir=Path.of(imageDir).toAbsolutePath().normalize();
        this.stockDir=Path.of(stockDir).toAbsolutePath().normalize();
        this.creatorMediaDir=Path.of(creatorMediaDir).toAbsolutePath().normalize();
        this.outputDir=Path.of(outputDir).toAbsolutePath().normalize();
        this.maxAudioBytes=maxAudioBytes;
    }

    @Transactional
    public VideoProjectResponse uploadVoiceover(UUID planId, MultipartFile file) {
        if(file==null||file.isEmpty()) throw new IllegalArgumentException("Voiceover file is required");
        if(file.getSize()>maxAudioBytes) throw new IllegalArgumentException("Voiceover exceeds the configured size limit");
        String type=Optional.ofNullable(file.getContentType()).orElse("").toLowerCase();
        if(!Set.of("audio/mpeg","audio/mp3","audio/wav","audio/x-wav","audio/mp4","audio/aac").contains(type))
            throw new IllegalArgumentException("Voiceover must be MP3, WAV, M4A or AAC audio");
        plans.findById(planId).orElseThrow(()->new IllegalArgumentException("Asset plan not found"));
        try {
            Path dir=outputDir.resolve("audio"); Files.createDirectories(dir);
            String extension=switch(type){case "audio/wav","audio/x-wav"->"wav";case "audio/mp4"->"m4a";case "audio/aac"->"aac";default->"mp3";};
            Path target=dir.resolve(planId+"."+extension).normalize();
            if(!target.startsWith(outputDir)) throw new IllegalArgumentException("Invalid voiceover storage path");
            file.transferTo(target);
            VideoProject project=projects.findByAssetPlanId(planId).orElseGet(()->new VideoProject(planId));
            project.setVoiceoverKey("audio/"+target.getFileName());
            return VideoProjectResponse.from(projects.save(project));
        } catch(Exception ex) { throw new IllegalStateException("Could not store voiceover",ex); }
    }

    @Transactional
    public VideoProjectResponse selectCreatorVoiceover(UUID planId, UUID mediaId) {
        plans.findById(planId).orElseThrow(()->new IllegalArgumentException("Asset plan not found"));
        CreatorMedia selected=creatorMedia.findById(mediaId)
            .orElseThrow(()->new IllegalArgumentException("Creator media not found"));
        if(!planId.equals(selected.getAssetPlanId()) || !"AUDIO".equals(selected.getCategory()))
            throw new IllegalArgumentException("Selected media must be an audio upload belonging to this asset plan");
        if(!"APPROVED".equals(selected.getReviewStatus()))
            throw new IllegalArgumentException("Only approved creator audio can be selected as voiceover");
        Path audio=creatorMediaDir.resolve(selected.getStorageKey()).normalize();
        if(!audio.startsWith(creatorMediaDir)||!Files.isRegularFile(audio))
            throw new IllegalStateException("Approved creator audio file is unavailable");
        VideoProject project=projects.findByAssetPlanId(planId).orElseGet(()->new VideoProject(planId));
        project.setVoiceoverKey("creator-media/"+selected.getStorageKey());
        VideoProject saved=projects.save(project);
        voiceoverSelections.save(new CreatorVoiceoverSelection(saved.getId(),selected.getId()));
        return VideoProjectResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<CreatorVoiceoverSelectionResponse> voiceoverSelections(UUID projectId) {
        if (!projects.existsById(projectId)) throw new IllegalArgumentException("Video project not found");
        return voiceoverSelections.findByVideoProjectIdOrderBySelectedAtDesc(projectId).stream()
            .map(CreatorVoiceoverSelectionResponse::from).toList();
    }

    @Transactional
    public VideoProjectResponse render(UUID planId) {
        AssetPlan plan=plans.findById(planId).orElseThrow(()->new IllegalArgumentException("Asset plan not found"));
        try {
            List<AssetItem> items=mapper.readValue(plan.getAssetsJson(),new TypeReference<>(){});
            List<VideoClip> clips=new ArrayList<>();
            for(AssetItem item:items.stream().sorted(Comparator.comparingInt(AssetItem::sequence)).toList()) {
                if(item.suggestedDurationSeconds()<=0) throw new IllegalArgumentException("Asset duration must be positive");
                if("AUDIO".equals(item.category())) continue;
                if("B_ROLL".equals(item.category())) {
                    StockSelection selected=stock.findByAssetPlanIdOrderByCreatedAtDesc(planId).stream()
                        .filter(s->s.getItemSequence()==item.sequence()&&"APPROVED".equals(s.getReviewStatus())&&s.getStorageKey()!=null)
                        .findFirst().orElseThrow(()->new IllegalStateException("Missing approved downloaded B-roll for asset "+item.sequence()));
                    Path source=stockDir.resolve(selected.getStorageKey()).normalize();
                    if(!source.startsWith(stockDir)||!Files.isRegularFile(source)) throw new IllegalStateException("Downloaded B-roll file is unavailable");
                    clips.add(new VideoClip(item.sequence(),source,true,item.suggestedDurationSeconds()));
                } else if(Set.of("VIDEO_CLIP","SCREEN_RECORDING").contains(item.category())) {
                    CreatorMedia selected=creatorMedia.findFirstByAssetPlanIdAndItemSequenceAndCategoryAndReviewStatusOrderByCreatedAtDesc(
                        planId,item.sequence(),item.category(),"APPROVED")
                        .orElseThrow(()->new IllegalStateException("Missing approved creator video for asset "+item.sequence()));
                    Path source=creatorMediaDir.resolve(selected.getStorageKey()).normalize();
                    if(!source.startsWith(creatorMediaDir)||!Files.isRegularFile(source))
                        throw new IllegalStateException("Approved creator video file is unavailable");
                    clips.add(new VideoClip(item.sequence(),source,true,item.suggestedDurationSeconds()));
                } else if(Set.of("STILL_IMAGE","DIAGRAM","TEXT_OVERLAY").contains(item.category())) {
                    GeneratedMedia selected=images.findByAssetPlanIdOrderByCreatedAtDesc(planId).stream()
                        .filter(m->m.getItemSequence()==item.sequence()&&"APPROVED".equals(m.getReviewStatus()))
                        .findFirst().orElseThrow(()->new IllegalStateException("Missing approved generated image for asset "+item.sequence()));
                    Path source=imageDir.resolve(selected.getStorageKey()).normalize();
                    if(!source.startsWith(imageDir)||!Files.isRegularFile(source)) throw new IllegalStateException("Generated image file is unavailable");
                    clips.add(new VideoClip(item.sequence(),source,false,item.suggestedDurationSeconds()));
                } else throw new IllegalStateException("Asset category "+item.category()+" needs a separate ingestion workflow");
            }
            if(clips.isEmpty()) throw new IllegalStateException("Asset plan has no renderable visual clips");
            VideoProject project=projects.findByAssetPlanId(planId).orElseGet(()->new VideoProject(planId));
            Path audio=null;
            if(project.getVoiceoverKey()!=null) {
                if(project.getVoiceoverKey().startsWith("creator-media/")) {
                    audio=creatorMediaDir.resolve(project.getVoiceoverKey().substring("creator-media/".length())).normalize();
                    if(!audio.startsWith(creatorMediaDir)) throw new IllegalStateException("Invalid creator voiceover storage path");
                } else {
                    audio=outputDir.resolve(project.getVoiceoverKey()).normalize();
                    if(!audio.startsWith(outputDir)) throw new IllegalStateException("Invalid voiceover storage path");
                }
                if(!Files.isRegularFile(audio)) throw new IllegalStateException("Voiceover file is unavailable");
            }
            Files.createDirectories(outputDir.resolve("renders"));
            String key="renders/"+planId+"-"+UUID.randomUUID()+".mp4";
            Path output=outputDir.resolve(key).normalize();
            renderer.render(clips,audio,plan.getAspectRatio(),output);
            if(!Files.isRegularFile(output)||Files.size(output)==0) throw new IllegalStateException("Video renderer produced no output");
            project.markRendered(key,clips.stream().mapToInt(VideoClip::durationSeconds).sum());
            return VideoProjectResponse.from(projects.save(project));
        } catch(IllegalArgumentException|IllegalStateException ex) { throw ex; }
        catch(Exception ex) { throw new IllegalStateException("Could not assemble video timeline",ex); }
    }

    @Transactional(readOnly=true)
    public Path content(UUID projectId) {
        VideoProject project=projects.findById(projectId).orElseThrow(()->new IllegalArgumentException("Video project not found"));
        if(project.getOutputKey()==null) throw new IllegalStateException("Video has not been rendered");
        Path file=outputDir.resolve(project.getOutputKey()).normalize();
        if(!file.startsWith(outputDir)||!Files.isRegularFile(file)) throw new IllegalStateException("Rendered video file is unavailable");
        return file;
    }
}
