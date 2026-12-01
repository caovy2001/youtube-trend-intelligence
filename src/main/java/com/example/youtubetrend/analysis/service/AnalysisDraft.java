package com.example.youtubetrend.analysis.service;

public record AnalysisDraft(
    String topic,
    String summary,
    String audienceFit,
    String hook,
    String contentAngle,
    String formatSuggestion
) {}
