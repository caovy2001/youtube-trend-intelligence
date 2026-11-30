package com.example.youtubetrend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.example.youtubetrend.collection.service.YouTubeApiProperties;

@SpringBootApplication
@EnableConfigurationProperties(YouTubeApiProperties.class)
public class YouTubeTrendApplication {
    public static void main(String[] args) {
        SpringApplication.run(YouTubeTrendApplication.class, args);
    }
}
