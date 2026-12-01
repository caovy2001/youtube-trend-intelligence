package com.example.youtubetrend.publishing.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;

public interface YouTubeAnalyticsApiClient {
    JsonNode queryVideoReport(String accessToken,String videoId,LocalDate startDate,LocalDate endDate);
}
