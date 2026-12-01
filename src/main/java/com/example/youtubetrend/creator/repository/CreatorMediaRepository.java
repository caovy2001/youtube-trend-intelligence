package com.example.youtubetrend.creator.repository;

import com.example.youtubetrend.creator.model.CreatorMedia;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreatorMediaRepository extends JpaRepository<CreatorMedia, UUID> {
    List<CreatorMedia> findByAssetPlanIdAndItemSequenceOrderByCreatedAtDesc(UUID planId, int sequence);
    Optional<CreatorMedia> findByAssetPlanIdAndItemSequenceAndCategoryAndSha256(
        UUID planId, int sequence, String category, String sha256);
    Optional<CreatorMedia> findFirstByAssetPlanIdAndItemSequenceAndCategoryAndReviewStatusOrderByCreatedAtDesc(
        UUID planId, int sequence, String category, String reviewStatus);
}
