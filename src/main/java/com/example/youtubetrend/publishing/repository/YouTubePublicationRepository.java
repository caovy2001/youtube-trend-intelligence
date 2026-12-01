package com.example.youtubetrend.publishing.repository;

import com.example.youtubetrend.publishing.model.YouTubePublication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface YouTubePublicationRepository extends JpaRepository<YouTubePublication,UUID> {
    Optional<YouTubePublication> findByVideoProjectId(UUID videoProjectId);
}
