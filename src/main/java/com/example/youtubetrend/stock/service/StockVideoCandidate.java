package com.example.youtubetrend.stock.service;

import java.util.List;

public record StockVideoCandidate(long id, String pageUrl, String previewUrl, int durationSeconds,
    int width, int height, String creatorName, String creatorUrl, List<StockVideoFile> files) {}