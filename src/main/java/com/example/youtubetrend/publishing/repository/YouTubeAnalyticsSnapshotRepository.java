package com.example.youtubetrend.publishing.repository;

import com.example.youtubetrend.publishing.model.YouTubeAnalyticsSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface YouTubeAnalyticsSnapshotRepository extends JpaRepository<YouTubeAnalyticsSnapshot,UUID> {
    List<YouTubeAnalyticsSnapshot> findByVideoProjectIdOrderByReportDateAsc(UUID projectId);
    Optional<YouTubeAnalyticsSnapshot> findByVideoProjectIdAndReportDate(UUID projectId, LocalDate date);
}
