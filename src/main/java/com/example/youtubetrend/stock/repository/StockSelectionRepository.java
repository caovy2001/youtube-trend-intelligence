package com.example.youtubetrend.stock.repository;

import com.example.youtubetrend.stock.model.StockSelection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface StockSelectionRepository extends JpaRepository<StockSelection,UUID> {
    List<StockSelection> findByAssetPlanIdOrderByCreatedAtDesc(UUID assetPlanId);
}