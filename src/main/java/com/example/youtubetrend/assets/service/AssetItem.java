package com.example.youtubetrend.assets.service;

import java.util.List;

public record AssetItem(
    int sequence,
    String sectionHeading,
    String category,
    String title,
    String purpose,
    String description,
    String productionPrompt,
    int timelineStartSeconds,
    int suggestedDurationSeconds,
    String aspectRatio,
    String suggestedProductionMethod,
    String rightsNotes,
    List<String> verificationNotes,
    String status
) {}