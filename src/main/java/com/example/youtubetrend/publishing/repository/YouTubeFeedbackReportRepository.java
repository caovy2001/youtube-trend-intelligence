package com.example.youtubetrend.publishing.repository;

import com.example.youtubetrend.publishing.model.YouTubeFeedbackReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface YouTubeFeedbackReportRepository extends JpaRepository<YouTubeFeedbackReport,UUID> {
    List<YouTubeFeedbackReport> findByVideoProjectIdOrderByGeneratedAtDesc(UUID projectId);
    Optional<YouTubeFeedbackReport> findFirstByVideoProjectIdOrderByGeneratedAtDesc(UUID projectId);
    int countByVideoProjectId(UUID projectId);
}
