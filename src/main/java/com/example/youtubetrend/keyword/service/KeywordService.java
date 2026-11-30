package com.example.youtubetrend.keyword.service;

import com.example.youtubetrend.channel.dto.ChannelResponse;
import com.example.youtubetrend.channel.service.ChannelService;
import com.example.youtubetrend.keyword.dto.*;
import com.example.youtubetrend.keyword.model.*;
import com.example.youtubetrend.keyword.repository.KeywordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional
public class KeywordService {
    private final ChannelService channels;
    private final KeywordRepository repository;
    private final KeywordExpansionProvider provider;

    public KeywordService(ChannelService channels, KeywordRepository repository, KeywordExpansionProvider provider) {
        this.channels = channels;
        this.repository = repository;
        this.provider = provider;
    }

    public List<KeywordResponse> generate(UUID channelId, KeywordGenerationRequest request) {
        ChannelResponse channel = channels.get(channelId);
        List<KeywordSuggestion> suggestions = new ArrayList<>();
        request.seedKeywords().forEach(seed ->
            suggestions.add(new KeywordSuggestion(seed.trim(), KeywordType.SEED)));
        suggestions.addAll(provider.expand(channel, request.seedKeywords(), request.resultLimit()));
        Map<String, KeywordSuggestion> unique = new LinkedHashMap<>();
        for (KeywordSuggestion item : suggestions) {
            String normalized = Keyword.normalize(item.text());
            if (!normalized.isBlank()) unique.putIfAbsent(normalized, item);
        }

        List<KeywordResponse> saved = new ArrayList<>();
        for (KeywordSuggestion item : unique.values()) {
            String normalized = Keyword.normalize(item.text());
            if (repository.existsByChannelIdAndNormalizedText(channelId, normalized)) continue;
            KeywordSource source = item.type() == KeywordType.SEED ? KeywordSource.USER : KeywordSource.AI;
            saved.add(KeywordResponse.from(repository.save(
                new Keyword(channelId, item.text(), item.type(), source))));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<KeywordResponse> list(UUID channelId) {
        channels.get(channelId);
        return repository.findByChannelIdOrderByCreatedAtDesc(channelId)
            .stream().map(KeywordResponse::from).toList();
    }
}
