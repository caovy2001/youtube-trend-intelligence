package com.example.youtubetrend.publishing.repository;

import com.example.youtubetrend.publishing.model.YouTubeCredential;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface YouTubeCredentialRepository extends JpaRepository<YouTubeCredential,UUID> {}
