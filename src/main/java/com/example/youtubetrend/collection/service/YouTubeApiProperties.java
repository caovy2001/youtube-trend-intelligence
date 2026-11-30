package com.example.youtubetrend.collection.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.youtube")
public class YouTubeApiProperties {
    private String apiKey = "";
    private String baseUrl = "https://www.googleapis.com/youtube/v3";
    private int maxRounds = 3;
    private int keywordsPerRound = 10;
    private int maxResultsPerKeyword = 10;
    private int minimumViews = 100;
    private int minimumAgeDays = 1;
    private int maximumAgeDays = 365;
    private double minimumOpportunityScore = 10.0;
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public int getMaxRounds() { return maxRounds; }
    public void setMaxRounds(int value) { this.maxRounds = Math.max(1, Math.min(3, value)); }
    public int getKeywordsPerRound() { return keywordsPerRound; }
    public void setKeywordsPerRound(int value) { this.keywordsPerRound = Math.max(5, Math.min(10, value)); }
    public int getMaxResultsPerKeyword() { return maxResultsPerKeyword; }
    public void setMaxResultsPerKeyword(int value) { this.maxResultsPerKeyword = Math.max(1, Math.min(50, value)); }
    public int getMinimumViews() { return minimumViews; }
    public void setMinimumViews(int value) { this.minimumViews = Math.max(0, value); }
    public int getMinimumAgeDays() { return minimumAgeDays; }
    public void setMinimumAgeDays(int value) { this.minimumAgeDays = Math.max(0, value); }
    public int getMaximumAgeDays() { return maximumAgeDays; }
    public void setMaximumAgeDays(int value) { this.maximumAgeDays = Math.max(1, value); }
    public double getMinimumOpportunityScore() { return minimumOpportunityScore; }
    public void setMinimumOpportunityScore(double value) { this.minimumOpportunityScore = Math.max(0, value); }
}
