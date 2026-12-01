package com.example.youtubetrend.publishing.repository;

import com.example.youtubetrend.publishing.model.YouTubeOAuthState;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface YouTubeOAuthStateRepository extends JpaRepository<YouTubeOAuthState,UUID> {
    Optional<YouTubeOAuthState> findByValue(String value);
}
