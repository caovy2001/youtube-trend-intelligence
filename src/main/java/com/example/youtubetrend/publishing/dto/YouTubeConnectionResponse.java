package com.example.youtubetrend.publishing.dto;

import java.time.OffsetDateTime;

public record YouTubeConnectionResponse(boolean connected,OffsetDateTime connectedAt) {}
