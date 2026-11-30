package com.example.youtubetrend.collection.repository;

import com.example.youtubetrend.collection.model.CollectedVideo;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CollectedVideoRepository extends JpaRepository<CollectedVideo, UUID> {
    List<CollectedVideo> findByChannelIdOrderByOpportunityScoreDesc(UUID channelId);
    boolean existsByCollectionRunIdAndYoutubeVideoId(UUID collectionRunId, String youtubeVideoId);
    List<CollectedVideo> findByCollectionRunIdOrderByOpportunityScoreDesc(UUID collectionRunId);
}
