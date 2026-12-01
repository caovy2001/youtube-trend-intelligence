package com.example.youtubetrend.media.service;

public interface ImageGenerationProvider {
    GeneratedImage generate(String prompt, String size, String quality);
    String modelName();
}