package com.example.youtubetrend.creator.repository;

import com.example.youtubetrend.creator.model.CreatorVoiceoverSelection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CreatorVoiceoverSelectionRepository extends JpaRepository<CreatorVoiceoverSelection, UUID> {
    List<CreatorVoiceoverSelection> findByVideoProjectIdOrderBySelectedAtDesc(UUID projectId);
}
