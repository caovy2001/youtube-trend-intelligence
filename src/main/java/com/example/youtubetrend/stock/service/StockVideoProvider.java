package com.example.youtubetrend.stock.service;

import java.util.List;

public interface StockVideoProvider {
    List<StockVideoCandidate> search(String query, String orientation, String size, int page, int perPage);
    StockVideoCandidate getVideo(long videoId);
    default String providerName() { return "PIXABAY"; }
}
