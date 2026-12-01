package com.example.youtubetrend.video.repository;

import com.example.youtubetrend.video.model.VideoProject;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface VideoProjectRepository extends JpaRepository<VideoProject,UUID> {
    Optional<VideoProject> findByAssetPlanId(UUID assetPlanId);
}
