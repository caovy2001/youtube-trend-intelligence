package com.example.youtubetrend.keyword.repository;

import com.example.youtubetrend.keyword.model.Keyword;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface KeywordRepository extends JpaRepository<Keyword, UUID> {
    List<Keyword> findByChannelIdOrderByCreatedAtDesc(UUID channelId);
    boolean existsByChannelIdAndNormalizedText(UUID channelId, String normalizedText);
}
