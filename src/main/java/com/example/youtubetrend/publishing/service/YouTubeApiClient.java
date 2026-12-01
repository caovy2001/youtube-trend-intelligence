package com.example.youtubetrend.publishing.service;

import java.nio.file.Path;
import java.util.List;

public interface YouTubeApiClient {
    String exchangeAuthorizationCode(String code,String redirectUri);
    String refreshAccessToken(String refreshToken);
    String uploadVideo(String accessToken,String title,String description,List<String> tags,String privacyStatus,Path videoFile);
    void setThumbnail(String accessToken,String videoId,Path thumbnailFile);
}
