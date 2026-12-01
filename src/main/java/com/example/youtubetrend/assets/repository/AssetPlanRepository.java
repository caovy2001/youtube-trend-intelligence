package com.example.youtubetrend.assets.repository;

import com.example.youtubetrend.assets.model.AssetPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AssetPlanRepository extends JpaRepository<AssetPlan, UUID> {
    List<AssetPlan> findByScriptIdOrderByCreatedAtDesc(UUID scriptId);
    int countByScriptId(UUID scriptId);
}