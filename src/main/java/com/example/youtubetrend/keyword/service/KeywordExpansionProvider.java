package com.example.youtubetrend.keyword.service;

import com.example.youtubetrend.channel.dto.ChannelResponse;
import java.util.List;

public interface KeywordExpansionProvider {
    List<KeywordSuggestion> expand(ChannelResponse channel, List<String> seeds, int limit);
}
