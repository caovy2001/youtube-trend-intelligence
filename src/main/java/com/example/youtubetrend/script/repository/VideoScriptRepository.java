package com.example.youtubetrend.script.repository;

import com.example.youtubetrend.channel.model.VideoFormat;
import com.example.youtubetrend.script.model.VideoScript;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface VideoScriptRepository extends JpaRepository<VideoScript, UUID> {
    List<VideoScript> findByOpportunityIdOrderByCreatedAtDesc(UUID opportunityId);
    int countByOpportunityIdAndFormat(UUID opportunityId, VideoFormat format);
}