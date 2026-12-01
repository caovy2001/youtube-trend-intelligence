package com.example.youtubetrend.creator.service;

import com.example.youtubetrend.assets.model.AssetPlan;
import com.example.youtubetrend.assets.repository.AssetPlanRepository;
import com.example.youtubetrend.assets.service.AssetItem;
import com.example.youtubetrend.creator.dto.CreatorMediaResponse;
import com.example.youtubetrend.creator.model.CreatorMedia;
import com.example.youtubetrend.creator.repository.CreatorMediaRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

@Service
public class CreatorMediaService {
    private final AssetPlanRepository plans;
    private final CreatorMediaRepository media;
    private final ObjectMapper mapper;
    private final Path storageRoot;
    private final long maxVideoBytes;
    private final long maxAudioBytes;

    public CreatorMediaService(AssetPlanRepository plans, CreatorMediaRepository media, ObjectMapper mapper,
        @Value("${app.creator-media.storage-directory:./data/creator-media}") String directory,
        @Value("${app.creator-media.max-video-bytes:262144000}") long maxVideoBytes,
        @Value("${app.creator-media.max-audio-bytes:52428800}") long maxAudioBytes) {
        this.plans = plans; this.media = media; this.mapper = mapper;
        this.storageRoot = Path.of(directory).toAbsolutePath().normalize();
        this.maxVideoBytes = maxVideoBytes; this.maxAudioBytes = maxAudioBytes;
    }

    @Transactional
    public CreatorMediaResponse upload(UUID planId, int sequence, String category, MultipartFile file) {
        if (sequence < 1) throw new IllegalArgumentException("Item sequence must be positive");
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Upload file is required");
        String normalizedCategory = category == null ? "" : category.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("VIDEO_CLIP", "SCREEN_RECORDING", "AUDIO").contains(normalizedCategory))
            throw new IllegalArgumentException("Category must be VIDEO_CLIP, SCREEN_RECORDING or AUDIO");
        long limit = "AUDIO".equals(normalizedCategory) ? maxAudioBytes : maxVideoBytes;
        if (file.getSize() > limit) throw new IllegalArgumentException("Upload exceeds the configured size limit");

        AssetPlan plan = plans.findById(planId).orElseThrow(() -> new IllegalArgumentException("Asset plan not found"));
        try {
            List<AssetItem> items = mapper.readValue(plan.getAssetsJson(), new TypeReference<>() {});
            AssetItem item = items.stream().filter(value -> value.sequence() == sequence).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Asset plan item not found"));
            if (!normalizedCategory.equals(item.category()))
                throw new IllegalArgumentException("Upload category must match the asset plan item category");

            String mime = detectMime(file);
            validateCategoryMime(normalizedCategory, mime);
            validateDeclaredType(file, mime);
            String checksum = checksum(file);
            Optional<CreatorMedia> existing = media.findByAssetPlanIdAndItemSequenceAndCategoryAndSha256(
                planId, sequence, normalizedCategory, checksum);
            if (existing.isPresent()) return CreatorMediaResponse.from(existing.get());

            String extension = extension(mime);
            String key = planId + "/" + sequence + "/" + UUID.randomUUID() + "." + extension;
            Path target = storageRoot.resolve(key).normalize();
            if (!target.startsWith(storageRoot)) throw new IllegalArgumentException("Invalid storage path");
            Files.createDirectories(target.getParent());
            try {
                try (InputStream input = file.getInputStream()) { Files.copy(input, target); }
                CreatorMedia saved = media.save(new CreatorMedia(planId, sequence, normalizedCategory,
                    safeFilename(file.getOriginalFilename()), mime, file.getSize(), checksum, key));
                return CreatorMediaResponse.from(saved);
            } catch (Exception ex) {
                Files.deleteIfExists(target);
                throw ex;
            }
        } catch (IllegalArgumentException ex) { throw ex; }
        catch (Exception ex) { throw new IllegalStateException("Could not store creator media", ex); }
    }

    @Transactional(readOnly = true)
    public List<CreatorMediaResponse> list(UUID planId, int sequence) {
        if (!plans.existsById(planId)) throw new IllegalArgumentException("Asset plan not found");
        return media.findByAssetPlanIdAndItemSequenceOrderByCreatedAtDesc(planId, sequence)
            .stream().map(CreatorMediaResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CreatorMediaResponse get(UUID mediaId) {
        CreatorMedia item = media.findById(mediaId).orElseThrow(() -> new IllegalArgumentException("Creator media not found"));
        return CreatorMediaResponse.from(item);
    }

    @Transactional
    public CreatorMediaResponse review(UUID mediaId, String status, String note) {
        CreatorMedia item = media.findById(mediaId).orElseThrow(() -> new IllegalArgumentException("Creator media not found"));
        item.review(status == null ? "" : status.trim().toUpperCase(Locale.ROOT), note);
        return CreatorMediaResponse.from(media.save(item));
    }

    @Transactional(readOnly = true)
    public Resource content(UUID mediaId) {
        CreatorMedia item = media.findById(mediaId).orElseThrow(() -> new IllegalArgumentException("Creator media not found"));
        Path path = storageRoot.resolve(item.getStorageKey()).normalize();
        if (!path.startsWith(storageRoot) || !Files.isRegularFile(path))
            throw new IllegalStateException("Creator media file is unavailable");
        return new FileSystemResource(path);
    }

    private String detectMime(MultipartFile file) throws Exception {
        byte[] header = new byte[16];
        int count;
        try (InputStream input = file.getInputStream()) { count = input.read(header); }
        if (count < 4) throw new IllegalArgumentException("Unsupported or malformed media file");
        if (starts(header, 0, "RIFF") && starts(header, 8, "WAVE")) return "audio/wav";
        if (starts(header, 0, "ID3") || (header[0] == (byte)0xFF && (header[1] & 0xE0) == 0xE0)) return "audio/mpeg";
        if ((header[0] & 0xFF) == 0xFF && (header[1] & 0xF6) == 0xF0) return "audio/aac";
        if (starts(header, 0, "....ftyp")) {
            String brand = new String(header, 8, 4, java.nio.charset.StandardCharsets.US_ASCII);
            return Set.of("M4A ", "M4B ", "M4P ").contains(brand) ? "audio/mp4" : "video/mp4";
        }
        if ((header[0] & 0xFF) == 0x1A && (header[1] & 0xFF) == 0x45 &&
            (header[2] & 0xFF) == 0xDF && (header[3] & 0xFF) == 0xA3) return "video/webm";
        throw new IllegalArgumentException("Unsupported or malformed media file");
    }

    private boolean starts(byte[] bytes, int offset, String value) {
        if ("....ftyp".equals(value)) return bytes.length >= 8 && bytes[4]=='f' && bytes[5]=='t' && bytes[6]=='y' && bytes[7]=='p';
        byte[] expected = value.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        if (offset + expected.length > bytes.length) return false;
        for (int i=0;i<expected.length;i++) if (bytes[offset+i] != expected[i]) return false;
        return true;
    }

    private void validateDeclaredType(MultipartFile file, String detectedMime) {
        String declared = file.getContentType();
        if (declared != null && !declared.isBlank() && !declared.equalsIgnoreCase(detectedMime)
            && !("audio/mp4".equals(detectedMime) && "video/mp4".equalsIgnoreCase(declared))) {
            throw new IllegalArgumentException("Declared content type does not match detected media type");
        }
        String filename = safeFilename(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        Set<String> allowed = switch (detectedMime) {
            case "video/mp4" -> Set.of(".mp4", ".m4v");
            case "video/webm" -> Set.of(".webm");
            case "audio/mpeg" -> Set.of(".mp3");
            case "audio/wav" -> Set.of(".wav");
            case "audio/mp4" -> Set.of(".m4a", ".mp4");
            case "audio/aac" -> Set.of(".aac");
            default -> Set.of();
        };
        if (allowed.stream().noneMatch(filename::endsWith))
            throw new IllegalArgumentException("File extension does not match detected media type");
    }

    private void validateCategoryMime(String category, String mime) {
        boolean valid = switch (category) {
            case "AUDIO" -> Set.of("audio/mpeg", "audio/wav", "audio/mp4", "audio/aac").contains(mime);
            case "VIDEO_CLIP", "SCREEN_RECORDING" -> Set.of("video/mp4", "video/webm").contains(mime);
            default -> false;
        };
        if (!valid) throw new IllegalArgumentException("Detected file type does not match upload category");
    }

    private String checksum(MultipartFile file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = file.getInputStream()) {
            byte[] buffer = new byte[8192]; int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private String extension(String mime) {
        return switch (mime) {
            case "video/mp4", "audio/mp4" -> "mp4";
            case "video/webm" -> "webm";
            case "audio/wav" -> "wav";
            case "audio/aac" -> "aac";
            default -> "mp3";
        };
    }

    private String safeFilename(String name) {
        String value = name == null ? "upload" : Path.of(name.replace('\\', '/')).getFileName().toString();
        value = value.replaceAll("[^A-Za-z0-9._ -]", "_");
        return value.length() > 255 ? value.substring(value.length()-255) : value;
    }
}
