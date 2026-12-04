package com.example.youtubetrend.stock.service;

import java.io.IOException;

public interface StockDownloadProvider {
    StockDownloadResponse download(String provider, String url) throws IOException, InterruptedException;
}
