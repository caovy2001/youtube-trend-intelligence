package com.example.youtubetrend.keyword.service;

import com.example.youtubetrend.channel.dto.ChannelResponse;
import com.example.youtubetrend.keyword.model.KeywordType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
@ConditionalOnProperty(name = "app.keyword.provider", havingValue = "rule-based", matchIfMissing = true)
public class RuleBasedKeywordExpansionProvider implements KeywordExpansionProvider {
    @Override
    public List<KeywordSuggestion> expand(ChannelResponse channel, List<String> seeds, int limit) {
        List<KeywordSuggestion> result = new ArrayList<>();
        for (String seed : seeds) {
            String s = seed.trim();
            result.add(new KeywordSuggestion(s, KeywordType.SEED));
            result.add(new KeywordSuggestion("what is " + s, KeywordType.QUESTION));
            result.add(new KeywordSuggestion("how does " + s + " work", KeywordType.QUESTION));
            result.add(new KeywordSuggestion(s + " explained", KeywordType.LONG_TAIL));
            result.add(new KeywordSuggestion("facts about " + s, KeywordType.RELATED));
            result.add(new KeywordSuggestion("future of " + s, KeywordType.RELATED));
            for (String pillar : channel.contentPillars()) {
                result.add(new KeywordSuggestion(s + " " + pillar.toLowerCase(), KeywordType.RELATED));
            }
        }
        return result.stream().limit(limit).toList();
    }
}
