package com.example.youtubetrend.collection;

import com.example.youtubetrend.collection.service.YouTubeApiProperties;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class YouTubeApiPropertiesTest {
    @Test
    void searchBudgetCannotExceedThreeRoundsOfTenKeywords() {
        YouTubeApiProperties properties = new YouTubeApiProperties();
        properties.setMaxRounds(99);
        properties.setKeywordsPerRound(99);
        assertEquals(3, properties.getMaxRounds());
        assertEquals(10, properties.getKeywordsPerRound());
    }

    @Test
    void keywordBatchCannotBeConfiguredBelowFive() {
        YouTubeApiProperties properties = new YouTubeApiProperties();
        properties.setKeywordsPerRound(1);
        assertEquals(5, properties.getKeywordsPerRound());
    }
}
