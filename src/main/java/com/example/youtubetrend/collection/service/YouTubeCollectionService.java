package com.example.youtubetrend.collection.service;

import com.example.youtubetrend.channel.model.Channel;
import com.example.youtubetrend.channel.repository.ChannelRepository;
import com.example.youtubetrend.collection.dto.*;
import com.example.youtubetrend.collection.model.*;
import com.example.youtubetrend.collection.repository.*;
import com.example.youtubetrend.common.exception.ResourceNotFoundException;
import com.example.youtubetrend.keyword.model.Keyword;
import com.example.youtubetrend.keyword.model.KeywordStatus;
import com.example.youtubetrend.keyword.repository.KeywordRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class YouTubeCollectionService {
    private final ChannelRepository channels;
    private final KeywordRepository keywords;
    private final CollectionRunRepository runs;
    private final CollectedVideoRepository videos;
    private final YouTubeApiClient youtube;
    private final YouTubeApiProperties properties;

    public YouTubeCollectionService(ChannelRepository channels, KeywordRepository keywords,
            CollectionRunRepository runs, CollectedVideoRepository videos,
            YouTubeApiClient youtube, YouTubeApiProperties properties) {
        this.channels = channels; this.keywords = keywords; this.runs = runs;
        this.videos = videos; this.youtube = youtube; this.properties = properties;
    }

    @Transactional
    public CollectionRunResponse collect(UUID channelId) {
        Channel channel = channels.findById(channelId)
                .orElseThrow(() -> new ResourceNotFoundException("Channel not found: " + channelId));
        if (properties.getApiKey() == null || properties.getApiKey().isBlank())
            throw new IllegalStateException("YouTube API key is not configured. Set YOUTUBE_API_KEY.");

        CollectionRun run = runs.save(new CollectionRun(channelId));
        List<Keyword> active = keywords.findByChannelIdOrderByCreatedAtDesc(channelId).stream()
                .filter(k -> k.getStatus() == KeywordStatus.ACTIVE).toList();
        if (active.isEmpty()) {
            run.finish(CollectionStatus.NO_RESULT, 0, 0, 0, 0);
            return CollectionRunResponse.from(runs.save(run));
        }

        int rounds = 0, searched = 0, found = 0, qualified = 0;
        boolean anyLowQuality = false;
        Set<String> searchedIds = new HashSet<>();
        Set<String> processedIds = new HashSet<>();
        Map<String, String> videoKeywords = new LinkedHashMap<>();
        try {
            int batchSize = properties.getKeywordsPerRound();
            int maxSearches = properties.getMaxRounds() * batchSize;
            List<Keyword> bounded = active.subList(0, Math.min(active.size(), maxSearches));
            for (int offset = 0; offset < bounded.size(); offset += batchSize) {
                rounds++;
                List<Keyword> batch = bounded.subList(offset, Math.min(offset + batchSize, bounded.size()));
                for (Keyword keyword : batch) {
                    searched++;
                    List<String> ids = youtube.searchVideoIds(keyword.getText(), regionCode(channel), languageCode(channel));
                    for (String id : ids) {
                        if (searchedIds.add(id)) videoKeywords.put(id, keyword.getText());
                    }
                }
                found = videoKeywords.size();
                List<String> ids = videoKeywords.keySet().stream().filter(id -> processedIds.add(id)).toList();
                for (int i = 0; i < ids.size(); i += 50) {
                    JsonNode detail = youtube.getVideos(ids.subList(i, Math.min(i + 50, ids.size())));
                    if (detail == null || !detail.path("items").isArray()) continue;
                    for (JsonNode item : detail.path("items")) {
                        CollectedVideo video = mapVideo(channelId, run.getId(), item, videoKeywords.get(item.path("id").asText()));
                        if (video == null) { anyLowQuality = true; continue; }
                        qualified++;
                        if (!videos.existsByCollectionRunIdAndYoutubeVideoId(run.getId(), video.getYoutubeVideoId())) videos.save(video);
                    }
                }
                if (videos.findByCollectionRunIdOrderByOpportunityScoreDesc(run.getId()).stream()
                        .anyMatch(v -> v.getOpportunityScore() >= properties.getMinimumOpportunityScore())) break;
            }
            boolean moreKeywords = active.size() > searched;
            List<CollectedVideo> runVideos = videos.findByCollectionRunIdOrderByOpportunityScoreDesc(run.getId());
            boolean hasOpportunity = runVideos.stream().anyMatch(v -> v.getOpportunityScore() >= properties.getMinimumOpportunityScore());
            CollectionStatus status;
            if (hasOpportunity) status = CollectionStatus.COMPLETED;
            else if (found == 0) status = moreKeywords ? CollectionStatus.EXHAUSTED : CollectionStatus.NO_RESULT;
            else if (qualified == 0) status = moreKeywords ? CollectionStatus.EXHAUSTED : CollectionStatus.LOW_QUALITY;
            else status = moreKeywords ? CollectionStatus.EXHAUSTED : CollectionStatus.NO_OPPORTUNITY;
            run.finish(status, rounds, searched, found, qualified);
        } catch (Exception ex) {
            run.fail(safeMessage(ex), rounds, searched, found, qualified);
        }
        return CollectionRunResponse.from(runs.save(run));
    }

    @Transactional(readOnly = true)
    public List<CollectedVideoResponse> listVideos(UUID channelId) {
        if (!channels.existsById(channelId)) throw new ResourceNotFoundException("Channel not found: " + channelId);
        return videos.findByChannelIdOrderByOpportunityScoreDesc(channelId).stream()
                .map(CollectedVideoResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CollectedVideoResponse> listRunVideos(UUID runId) {
        if (!runs.existsById(runId)) throw new ResourceNotFoundException("Collection run not found: " + runId);
        return videos.findByCollectionRunIdOrderByOpportunityScoreDesc(runId).stream()
                .map(CollectedVideoResponse::from).toList();
    }

    private CollectedVideo mapVideo(UUID channelId, UUID runId, JsonNode item, String keyword) {
        String id = item.path("id").asText("");
        JsonNode snippet = item.path("snippet"), stats = item.path("statistics"), content = item.path("contentDetails");
        long views = stats.path("viewCount").asLong(0), likes = stats.path("likeCount").asLong(0);
        long comments = stats.path("commentCount").asLong(0);
        OffsetDateTime published;
        try { published = OffsetDateTime.parse(snippet.path("publishedAt").asText()); }
        catch (Exception ignored) { return null; }
        long ageDays = Math.max(1, Duration.between(published, OffsetDateTime.now(ZoneOffset.UTC)).toDays());
        if (views < properties.getMinimumViews() || ageDays < properties.getMinimumAgeDays()
                || ageDays > properties.getMaximumAgeDays()) return null;
        long duration = parseDuration(content.path("duration").asText("PT0S"));
        double velocity = views / (double) ageDays;
        double engagement = views == 0 ? 0 : (likes + comments) * 100.0 / views;
        double score = Math.min(70, Math.log10(velocity + 1) * 15)
                + Math.min(30, engagement * 5);
        String thumb = snippet.path("thumbnails").path("high").path("url").asText(
                snippet.path("thumbnails").path("medium").path("url").asText(""));
        return new CollectedVideo(channelId, runId, id, snippet.path("title").asText("Untitled"),
                snippet.path("description").asText(""), snippet.path("channelTitle").asText(""),
                published, thumb, views, likes, comments, duration, velocity, engagement, score, keyword);
    }

    private long parseDuration(String value) {
        try { return Duration.parse(value).getSeconds(); } catch (Exception ignored) { return 0; }
    }
    private String regionCode(Channel channel) {
        String market = channel.getTargetMarket();
        if (market == null) return "US";
        return switch (market.trim().toLowerCase(Locale.ROOT)) {
            case "vietnam", "việt nam", "vn" -> "VN";
            case "united states", "usa", "us" -> "US";
            case "united kingdom", "uk" -> "GB";
            default -> "US";
        };
    }
    private String languageCode(Channel channel) {
        String language = channel.getTargetLanguage();
        if (language == null) return "en";
        return switch (language.trim().toLowerCase(Locale.ROOT)) {
            case "vietnamese", "tiếng việt", "vi" -> "vi";
            case "english", "en" -> "en";
            case "japanese", "ja" -> "ja";
            case "korean", "ko" -> "ko";
            default -> "en";
        };
    }
    private String safeMessage(Exception ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) return ex.getClass().getSimpleName();
        return message.length() > 950 ? message.substring(0, 950) : message;
    }
}
