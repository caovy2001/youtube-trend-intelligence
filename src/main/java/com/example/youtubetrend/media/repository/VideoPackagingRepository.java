package com.example.youtubetrend.media.repository;

import com.example.youtubetrend.media.model.VideoPackaging;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface VideoPackagingRepository extends JpaRepository<VideoPackaging,UUID> {
    List<VideoPackaging> findByAssetPlanIdOrderByCreatedAtDesc(UUID assetPlanId);
    int countByAssetPlanId(UUID assetPlanId);
}
