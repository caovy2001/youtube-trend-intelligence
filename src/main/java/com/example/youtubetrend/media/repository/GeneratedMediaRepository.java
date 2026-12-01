package com.example.youtubetrend.media.repository;

import com.example.youtubetrend.media.model.GeneratedMedia;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface GeneratedMediaRepository extends JpaRepository<GeneratedMedia, UUID> {
    List<GeneratedMedia> findByAssetPlanIdOrderByCreatedAtDesc(UUID assetPlanId);
    int countByAssetPlanIdAndItemSequence(UUID assetPlanId, int itemSequence);
}