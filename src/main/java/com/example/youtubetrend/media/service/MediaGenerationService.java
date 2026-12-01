package com.example.youtubetrend.media.service;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.assets.service.AssetItem;
import com.example.youtubetrend.media.dto.GeneratedMediaResponse;
import com.example.youtubetrend.media.model.GeneratedMedia;
import com.example.youtubetrend.media.repository.GeneratedMediaRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.file.*;
import java.util.*;

@Service
public class MediaGenerationService {
    private final AssetPlanRepository plans;
    private final GeneratedMediaRepository media;
    private final ImageGenerationProvider provider;
    private final ObjectMapper mapper;
    private final Path storageDirectory;
    private final String quality;

    public MediaGenerationService(AssetPlanRepository plans, GeneratedMediaRepository media,
        ImageGenerationProvider provider, ObjectMapper mapper,
        @Value("${app.media.storage-directory:./data/generated-media}") String storageDirectory,
        @Value("${app.media.quality:medium}") String quality) {
        this.plans = plans;
        this.media = media;
        this.provider = provider;
        this.mapper = mapper;
        this.storageDirectory = Paths.get(storageDirectory).toAbsolutePath().normalize();
        this.quality = quality;
    }

    @Transactional
    public GeneratedMediaResponse generate(UUID planId, int sequence) {
        AssetPlan plan = plans.findById(planId)
            .orElseThrow(() -> new IllegalArgumentException("Asset plan not found"));
        try {
            List<AssetItem> items = mapper.readValue(plan.getAssetsJson(), new TypeReference<>() {});
            AssetItem item = items.stream().filter(candidate -> candidate.sequence() == sequence)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Asset item not found"));
            if (!Set.of("STILL_IMAGE", "DIAGRAM", "TEXT_OVERLAY").contains(item.category())) {
                throw new IllegalArgumentException("Image generation is not supported for asset category: " + item.category());
            }
            String size = plan.getFormat().name().equals("SHORTS") ? "1024x1536" : "1536x1024";
            GeneratedImage image = provider.generate(item.productionPrompt(), size, quality);
            if (!"image/png".equalsIgnoreCase(image.mimeType())) {
                throw new IllegalStateException("Image provider returned an unsupported content type");
            }
            Files.createDirectories(storageDirectory);
            String key = UUID.randomUUID() + ".png";
            Path target = storageDirectory.resolve(key).normalize();
            if (!target.getParent().equals(storageDirectory)) throw new IllegalStateException("Invalid media storage key");
            Files.write(target, image.bytes(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            try {
                int version = media.countByAssetPlanIdAndItemSequence(planId, sequence) + 1;
                GeneratedMedia saved = media.save(new GeneratedMedia(planId, sequence, version,
                    item.productionPrompt(), key, image.mimeType(), image.bytes().length,
                    "OPENAI", provider.modelName(), quality, size));
                return GeneratedMediaResponse.from(saved);
            } catch (Exception ex) {
                Files.deleteIfExists(target);
                throw ex;
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Could not generate or store image", ex);
        }
    }


    @Transactional
    public GeneratedMediaResponse generateThumbnail(UUID planId, String prompt) {
        if (prompt == null || prompt.isBlank()) throw new IllegalArgumentException("Thumbnail prompt is required");
        plans.findById(planId).orElseThrow(() -> new IllegalArgumentException("Asset plan not found"));
        try {
            String thumbnailPrompt = prompt + ". Create a YouTube thumbnail with a clear focal point, strong contrast, visual hierarchy, no logo, watermark or fabricated text.";
            GeneratedImage generated = provider.generate(thumbnailPrompt, "1536x1024", quality);
            if (!"image/png".equalsIgnoreCase(generated.mimeType())) throw new IllegalStateException("Image provider returned an unsupported content type");
            java.awt.image.BufferedImage source = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(generated.bytes()));
            if (source == null) throw new IllegalStateException("Generated thumbnail is not a valid image");
            int width=source.getWidth(), height=source.getHeight(), cropWidth=width, cropHeight=(int)Math.round(width/(16.0/9.0));
            if(cropHeight>height){cropHeight=height;cropWidth=(int)Math.round(height*(16.0/9.0));}
            java.awt.image.BufferedImage crop=source.getSubimage((width-cropWidth)/2,(height-cropHeight)/2,cropWidth,cropHeight);
            java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(1280,720,java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D graphics=image.createGraphics();
            graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(crop,0,0,1280,720,null);graphics.dispose();
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(image,"png",out);byte[] bytes=out.toByteArray();
            Files.createDirectories(storageDirectory);
            String key=UUID.randomUUID()+".png";Path target=storageDirectory.resolve(key).normalize();
            if(!target.getParent().equals(storageDirectory))throw new IllegalStateException("Invalid media storage key");
            Files.write(target,bytes,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            try{
                GeneratedMedia record=new GeneratedMedia(planId,0,media.countByAssetPlanIdAndItemSequence(planId,0)+1,
                    thumbnailPrompt,key,"image/png",bytes.length,"OPENAI",provider.modelName(),quality,"1280x720");
                record.setMediaType("THUMBNAIL");
                return GeneratedMediaResponse.from(media.save(record));
            }catch(Exception ex){Files.deleteIfExists(target);throw ex;}
        }catch(IllegalArgumentException|IllegalStateException ex){throw ex;}
        catch(Exception ex){throw new IllegalStateException("Could not generate YouTube thumbnail",ex);}
    }

    @Transactional(readOnly = true)
    public List<GeneratedMediaResponse> list(UUID planId) {
        if (!plans.existsById(planId)) throw new IllegalArgumentException("Asset plan not found");
        return media.findByAssetPlanIdOrderByCreatedAtDesc(planId).stream()
            .map(GeneratedMediaResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public GeneratedMediaResponse get(UUID id) {
        return GeneratedMediaResponse.from(media.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Generated media not found")));
    }

    @Transactional
    public GeneratedMediaResponse review(UUID id, String status, String note) {
        GeneratedMedia record = media.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Generated media not found"));
        record.review(status, note);
        return GeneratedMediaResponse.from(record);
    }

    @Transactional(readOnly = true)
    public StoredImage content(UUID id) {
        GeneratedMedia record = media.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Generated media not found"));
        try {
            Path file = storageDirectory.resolve(record.getStorageKey()).normalize();
            if (!file.getParent().equals(storageDirectory)) throw new IllegalStateException("Invalid media storage key");
            return new StoredImage(Files.readAllBytes(file), record.getMimeType());
        } catch (Exception ex) {
            throw new IllegalStateException("Generated image file is unavailable", ex);
        }
    }

    public record StoredImage(byte[] bytes, String mimeType) {}
}