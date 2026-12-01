package com.example.youtubetrend.keyword.service;

import com.example.youtubetrend.channel.dto.ChannelResponse;
import com.example.youtubetrend.keyword.model.KeywordType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.keyword.provider", havingValue = "rule-based")
public class RuleBasedKeywordExpansionProvider implements KeywordExpansionProvider {
    @Override
    public List<KeywordSuggestion> expand(ChannelResponse channel, List<String> seeds, int limit) {
        List<KeywordSuggestion> result = new ArrayList<>();
        for (String seed : seeds) {
            String value = seed.trim();
            result.add(new KeywordSuggestion(value, KeywordType.SEED));
            result.add(new KeywordSuggestion("what is " + value, KeywordType.QUESTION));
            result.add(new KeywordSuggestion("how does " + value + " work", KeywordType.QUESTION));
            result.add(new KeywordSuggestion(value + " explained", KeywordType.LONG_TAIL));
            result.add(new KeywordSuggestion("facts about " + value, KeywordType.RELATED));
            result.add(new KeywordSuggestion("future of " + value, KeywordType.RELATED));
            for (String pillar : channel.contentPillars()) {
                result.add(new KeywordSuggestion(value + " " + pillar.toLowerCase(), KeywordType.RELATED));
            }
        }
        return result.stream().limit(limit).toList();
    }
}
