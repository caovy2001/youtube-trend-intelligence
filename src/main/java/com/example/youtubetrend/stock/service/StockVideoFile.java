package com.example.youtubetrend.stock.service;

public record StockVideoFile(long id, String quality, String fileType, int width, int height, String downloadUrl) {}